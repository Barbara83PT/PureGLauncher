package io.pureg.launcher.feature.watchnext

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class SimklIntegrationTest {

    @Test
    fun simklParser_parsesOAuth2DeviceCode() {
        val pin = SimklParser.parseDeviceAuthorization(
            """{"device_code":"dev-abc","user_code":"NYEP-70S7","verification_uri":"https://simkl.com/pin","verification_uri_complete":"https://simkl.com/pin?user_code=NYEP-70S7","expires_in":900,"interval":5}""",
        )
        assertEquals("NYEP-70S7", pin?.userCode)
        assertEquals("dev-abc", pin?.deviceCode)
        assertEquals("https://simkl.com/pin", pin?.verificationUrl)
        assertEquals(900, pin?.expiresInSeconds)
        assertEquals(5, pin?.intervalSeconds)
    }

    @Test
    fun simklParser_tokenStates_matchRfc8628() {
        assertTrue(
            SimklParser.parseToken(
                """{"error":"authorization_pending","error_description":"The user has not yet approved this device"}""",
                400,
            ) is SimklPinPollResult.Pending,
        )
        val slow = SimklParser.parseToken(
            """{"error":"slow_down","error_description":"Polling too fast; add 5 seconds to your interval"}""",
            400,
        )
        assertTrue(slow is SimklPinPollResult.SlowDown)
        assertTrue((slow as SimklPinPollResult.SlowDown).intervalSeconds >= 5)

        val auth = SimklParser.parseToken("""{"access_token":"tok-123","token_type":"bearer"}""", 200)
        assertEquals("tok-123", (auth as SimklPinPollResult.Authorized).accessToken)

        assertTrue(SimklParser.parseToken("""{"error":"expired_token"}""", 400) is SimklPinPollResult.Expired)
        assertTrue(SimklParser.parseToken("""{"error":"access_denied"}""", 400) is SimklPinPollResult.Expired)
    }

    @Test
    fun simklParser_legacyPinFlowStillSupported() {
        assertTrue(SimklParser.parsePinPoll("""{"result":"KO","message":"Authorization pending"}""", 200) is SimklPinPollResult.Pending)
        val auth = SimklParser.parsePinPoll("""{"result":"OK","access_token":"tok-123"}""", 200)
        assertEquals("tok-123", (auth as SimklPinPollResult.Authorized).accessToken)
        assertTrue(SimklParser.parsePinPoll("""{"result":"KO","message":"Expired"}""", 200) is SimklPinPollResult.Expired)
    }

    @Test
    fun simklAuthClient_distinguishesMissingClientIdFromHttpError() = runBlocking {
        val client = SimklPinAuthClient(
            appVersionProvider = { "0.0.23" },
            httpPost = { SimklHttpResponse(500, """{"message":"boom"}""") },
        )
        val missing = client.requestDeviceAuthorization("   ")
        assertEquals(SimklAuthError.ClientIdMissing, missing.error)
        assertNull(missing.pinCode)

        val httpFailure = client.requestDeviceAuthorization("cid-99")
        assertTrue(httpFailure.error is SimklAuthError.Http)
        assertEquals(500, (httpFailure.error as SimklAuthError.Http).code)
    }

    @Test
    fun simklAuthClient_postsToOAuth2DeviceAndTokenWithRequiredParams() = runBlocking {
        val posts = mutableListOf<SimklHttpPost>()
        val client = SimklPinAuthClient(
            appVersionProvider = { "0.0.23" },
            httpPost = { request ->
                posts.add(request)
                if (request.url.contains("/oauth2/device")) {
                    SimklHttpResponse(
                        200,
                        """{"device_code":"dev-1","user_code":"NYEP-70S7","verification_uri":"https://simkl.com/pin","expires_in":900,"interval":5}""",
                    )
                } else {
                    SimklHttpResponse(200, """{"access_token":"tok"}""")
                }
            },
        )
        val authorization = client.requestDeviceAuthorization("cid-99")
        assertEquals("dev-1", authorization.pinCode?.deviceCode)

        val poll = client.pollDeviceToken("cid-99", "dev-1")
        assertTrue(poll is SimklPinPollResult.Authorized)

        assertEquals(2, posts.size)
        posts.forEach { request ->
            assertTrue(request.url.contains("client_id=cid-99"))
            assertTrue(request.url.contains("app-name=PureG+Launcher"))
            assertTrue(request.url.contains("app-version=0.0.23"))
            assertTrue("payload deve conter client_id", request.jsonBody.contains("\"client_id\":\"cid-99\""))
        }
        assertTrue(posts[0].url.contains("/oauth2/device"))
        assertTrue(posts[1].url.contains("/oauth2/token"))
        assertTrue(
            "token deve usar grant_type device_code",
            posts[1].jsonBody.contains("urn:ietf:params:oauth:grant-type:device_code"),
        )
    }

    @Test
    fun simklUrls_includeClientIdAppNameAndAppVersion() = runBlocking {
        val capturedUrls = mutableListOf<String>()
        val authClient = SimklPinAuthClient(
            appVersionProvider = { "0.0.21" },
            httpPost = { request ->
                capturedUrls.add(request.url)
                SimklHttpResponse(200, """{"device_code":"d","user_code":"XYZ12","expires_in":900,"interval":5}""")
            },
        )
        authClient.requestPin("cid-99")
        authClient.pollPinStatus("cid-99", "XYZ12")

        assertEquals(2, capturedUrls.size)
        capturedUrls.forEach { url ->
            assertTrue(url.contains("client_id=cid-99"))
            assertTrue(url.contains("app-name=PureG+Launcher"))
            assertTrue(url.contains("app-version=0.0.21"))
        }
    }

    @Test
    fun simklSource_twoPhaseIncrementalSync_usesDateFromAndMergesCache() = runBlocking {
        val tempDir = createTempDirectory("simkl_source_test").toFile()
        try {
            var currentServerTimestamp = "2026-12-01T10:00:00Z"
            val requestedUrls = mutableListOf<String>()
            var allItemsCalls = 0

            val source = SimklContinueWatchingSource(
                diskCache = SimklDiskCache(File(tempDir, "simkl_cache.json")),
                clientIdProvider = { "client-id" },
                accessTokenProvider = { "access-token" },
                appVersionProvider = { "0.0.21" },
                httpGet = { url, _ ->
                    requestedUrls.add(url)
                    if (url.contains("/sync/activities")) {
                        SimklHttpResponse(
                            200,
                            """{"all":"$currentServerTimestamp","shows":{"watching":"$currentServerTimestamp"}}""",
                        )
                    } else {
                        allItemsCalls++
                        if (!url.contains("date_from=")) {
                            SimklHttpResponse(
                                200,
                                """{"shows":[{"status":"watching","last_watched_at":"2026-12-01T10:00:00Z","next_to_watch":"S01E03","watched_episodes_count":2,"total_episodes_count":10,"show":{"title":"Silo","year":2023,"ids":{"simkl":101,"tmdb":125988,"imdb":"tt14688458"}}}]}""",
                            )
                        } else {
                            // Delta: Silo passou a completed (deve ser removido) e entrou Severance em watching
                            SimklHttpResponse(
                                200,
                                """{"shows":[{"status":"completed","last_watched_at":"2026-12-02T12:00:00Z","show":{"title":"Silo","year":2023,"ids":{"simkl":101,"tmdb":125988}}},{"status":"watching","last_watched_at":"2026-12-02T12:05:00Z","next_to_watch":"S02E01","show":{"title":"Severance","year":2022,"ids":{"simkl":202,"tmdb":95396}}}]}""",
                            )
                        }
                    }
                },
            )

            // 1.ª sincronização (sem timestamp guardado)
            val first = source.syncItems()
            assertEquals(1, allItemsCalls)
            assertEquals(1, first.size)
            assertEquals("Silo", first[0].title)

            // 2.ª sincronização com timestamp inalterado -> não chama /sync/all-items
            val second = source.syncItems()
            assertEquals(1, allItemsCalls)
            assertEquals(first, second)

            // 3.ª sincronização com timestamp alterado -> usa date_from=<TIMESTAMP_GUARDADO> e faz merge incremental
            currentServerTimestamp = "2026-12-02T12:05:00Z"
            val third = source.syncItems()
            assertEquals(2, allItemsCalls)
            val deltaUrl = requestedUrls.last { it.contains("/sync/all-items") }
            assertTrue(deltaUrl.contains("date_from=2026-12-01T10%3A00%3A00Z"))
            assertTrue(deltaUrl.contains("client_id=client-id"))
            assertTrue(deltaUrl.contains("app-name=PureG+Launcher"))
            assertTrue(deltaUrl.contains("app-version=0.0.21"))
            assertEquals(1, third.size)
            assertEquals("Severance", third[0].title)

            source.clearCache()
            assertTrue(source.loadCachedItems().isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun merger_deduplicatesByTmdbOrTitleYear_preservingWatchNextPlaybackIntent() {
        val watchNext = listOf(
            ContinueWatchingItem(
                id = "wn-1",
                source = ContinueWatchingSourceType.WATCH_NEXT,
                title = "Silo (2023)",
                releaseYear = 2023,
                progressPercent = 45,
                packageName = "com.stremio.one",
                appLabel = "Stremio",
                playbackIntentUri = "intent://wn/silo#Intent;end",
                fallbackImageUri = "https://example.com/silo.jpg",
            ),
        )
        val simkl = listOf(
            ContinueWatchingItem(
                id = "simkl:show:101",
                source = ContinueWatchingSourceType.SIMKL,
                title = "Silo",
                subtitle = "S01E03",
                releaseYear = 2023,
                packageName = "",
                appLabel = "Simkl",
                tmdbId = 125988,
                imdbId = "tt14688458",
                simklId = 101L,
                mediaType = "show",
                lastEngagementMillis = 999L,
            ),
            ContinueWatchingItem(
                id = "simkl:movie:202",
                source = ContinueWatchingSourceType.SIMKL,
                title = "Duna: Parte Dois",
                releaseYear = 2024,
                packageName = "",
                appLabel = "Simkl",
                tmdbId = 693134,
                imdbId = "tt15239678",
                simklId = 202L,
                mediaType = "movie",
                lastEngagementMillis = 888L,
            ),
        )

        val merged = ContinueWatchingMerger.merge(watchNext, simkl)

        assertEquals(2, merged.size)
        assertEquals("intent://wn/silo#Intent;end", merged[0].playbackIntentUri)
        assertEquals(125988, merged[0].tmdbId)
        assertEquals("tt14688458", merged[0].imdbId)
        assertEquals("S01E03", merged[0].subtitle)
        assertEquals("Duna: Parte Dois", merged[1].title)
    }

    @Test
    fun tmdbClient_prefersDirectIdLookupBeforeTextSearch() = runBlocking {
        val tempDir = createTempDirectory("tmdb_id_lookup").toFile()
        try {
            val requestedUrls = mutableListOf<String>()
            val client = TmdbEnrichmentClient(
                diskCache = TmdbDiskCache(File(tempDir, "cache.json")),
                httpGet = { url, _ ->
                    requestedUrls.add(url)
                    when {
                        url.contains("/tv/125988/images") -> """{"logos":[{"file_path":"/silo.png"}]}"""
                        url.contains("/tv/125988") -> """{"id":125988,"vote_average":8.1,"overview":"Silo overview","backdrop_path":"/silo_bd.jpg","genres":[{"name":"Sci-Fi"}]}"""
                        else -> null
                    }
                },
            )
            val simklItem = ContinueWatchingItem(
                id = "simkl:show:101",
                source = ContinueWatchingSourceType.SIMKL,
                title = "Silo",
                releaseYear = 2023,
                packageName = "",
                tmdbId = 125988,
                mediaType = "show",
            )

            val enriched = client.enrichItem(simklItem, readAccessToken = "token-teste", languageTag = "pt-PT")

            assertTrue(requestedUrls.none { it.contains("/search/multi") })
            assertTrue(requestedUrls.any { it.contains("/3/tv/125988") })
            assertEquals("https://image.tmdb.org/t/p/w1280/silo_bd.jpg", enriched.backdropUrl)
            assertEquals("https://image.tmdb.org/t/p/w500/silo.png", enriched.logoUrl)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun simklPlaybackResolver_buildsStremioDeepLinksAndAutoPriority() {
        assertEquals(
            "stremio:///detail/movie/tt15239678",
            SimklPlaybackResolver.buildStremioDetailUri("tt15239678", "movie"),
        )
        assertEquals(
            "stremio:///detail/series/tt14688458",
            SimklPlaybackResolver.buildStremioDetailUri("tt14688458", "show"),
        )
        assertNull(SimklPlaybackResolver.buildStremioDetailUri(null, "movie"))
        assertNull(SimklPlaybackResolver.buildStremioDetailUri("", "movie"))

        assertEquals(
            SimklPlaybackTarget.STREMIO,
            SimklPlaybackResolver.resolveEffectiveTarget(
                SimklPlaybackTarget.AUTO,
                setOf("org.xbmc.kodi", "com.stremio.one"),
            ),
        )
        assertEquals(
            SimklPlaybackTarget.JELLYFIN,
            SimklPlaybackResolver.resolveEffectiveTarget(
                SimklPlaybackTarget.AUTO,
                setOf("org.jellyfin.androidtv", "org.xbmc.kodi"),
            ),
        )
        assertEquals(
            SimklPlaybackTarget.ANDROID_TV_SEARCH,
            SimklPlaybackResolver.resolveEffectiveTarget(SimklPlaybackTarget.AUTO, emptySet()),
        )
    }
}
