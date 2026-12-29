package io.pureg.launcher.feature.debloat

import io.pureg.launcher.R
import io.pureg.launcher.feature.watchnext.WatchNextOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CleanYourTvBridgeParserTest {

    @Test
    fun `parseWatchNextPayload separa watch next e preview channels corretamente`() {
        val json = """
            [
              {
                "id": "wn-10",
                "packageName": "com.netflix.ninja",
                "appLabel": "Netflix",
                "title": "Dark",
                "episodeTitle": "Secrets",
                "seasonNumber": "1",
                "episodeNumber": "1",
                "posterUri": "https://example.com/dark.jpg",
                "intentUri": "intent:#Intent;package=com.netflix.ninja;end",
                "progressFraction": 0.45,
                "lastEngagementMillis": 2000,
                "origin": "WATCH_NEXT_PROVIDER",
                "isPriorityWatchNext": true,
                "isFromContinueChannel": false
              },
              {
                "id": "pv-20",
                "packageName": "org.xbmc.kodi",
                "appLabel": "Kodi",
                "title": "Dune",
                "episodeTitle": null,
                "seasonNumber": null,
                "episodeNumber": null,
                "progressFraction": 0.2,
                "lastEngagementMillis": 1000,
                "origin": "PREVIEW_CHANNEL",
                "isPriorityWatchNext": false,
                "isFromContinueChannel": true
              }
            ]
        """.trimIndent()

        val result = CleanYourTvBridgeParser.parseWatchNextPayload(
            rawJson = json,
            adbStatus = "CONNECTED",
            diagnosticSummary = "ok",
            watchNextRawCount = 1,
            previewRawCount = 1,
            channelRawCount = 1,
        )

        assertEquals("CONNECTED", result.adbStatus)
        assertEquals(1, result.watchNextItems.size)
        assertEquals(1, result.previewItems.size)
        assertEquals(2, result.items.size)
        assertEquals(WatchNextOrigin.WATCH_NEXT_PROVIDER, result.watchNextItems.first().origin)
        assertEquals("Dark", result.watchNextItems.first().title)
        assertEquals("1", result.watchNextItems.first().seasonNumber)
        assertEquals(0.45f, result.watchNextItems.first().progressFraction ?: 0f, 0.001f)
        assertNull(result.previewItems.first().episodeTitle)
        assertTrue(result.previewItems.first().isFromContinueChannel)
    }

    @Test
    fun `parseWatchNextJsonArray devolve lista vazia quando json e invalido`() {
        assertEquals(emptyList<Any>(), CleanYourTvBridgeParser.parseWatchNextJsonArray("{invalido"))
        assertEquals(emptyList<Any>(), CleanYourTvBridgeParser.parseWatchNextJsonArray(""))
    }

    @Test
    fun `CompanionAdbStatusFormatter traduz estados ADB e Bridge usa fading edge sem truncar subtitulos`() {
        assertEquals(
            R.string.companion_adb_status_connected,
            CompanionAdbStatusFormatter.resolveStatusLabelRes("CONNECTED"),
        )
        assertEquals(
            R.string.companion_adb_status_connected,
            CompanionAdbStatusFormatter.resolveStatusLabelRes("connected"),
        )
        assertEquals(
            R.string.companion_adb_status_connecting,
            CompanionAdbStatusFormatter.resolveStatusLabelRes("CONNECTING"),
        )
        assertEquals(
            R.string.companion_adb_status_connecting,
            CompanionAdbStatusFormatter.resolveStatusLabelRes("AUTHORIZING"),
        )
        assertEquals(
            R.string.companion_adb_status_error,
            CompanionAdbStatusFormatter.resolveStatusLabelRes("ERROR"),
        )
        assertEquals(
            R.string.companion_adb_status_disconnected,
            CompanionAdbStatusFormatter.resolveStatusLabelRes("DISCONNECTED"),
        )
        assertEquals(
            R.string.companion_adb_status_disconnected,
            CompanionAdbStatusFormatter.resolveStatusLabelRes(""),
        )

        val srcRoot = listOf(File("src"), File("app/src")).first { it.isDirectory }
        val bridgeUiSrc = File(srcRoot, "github/java/io/pureg/launcher/feature/debloat/CleanYourTvCompanionUi.kt").readText()
        assertTrue(bridgeUiSrc.contains("CompanionAdbStatusFormatter.resolveStatusLabelRes"))
        assertTrue(bridgeUiSrc.contains("verticalFadingEdges("))
        assertTrue(bridgeUiSrc.contains("subtitleMaxLines = Int.MAX_VALUE"))
        assertTrue(bridgeUiSrc.contains("bottom = 28.dp"))
    }

    @Test
    fun `resolveCompatibleVersionCode aceita Long e faz fallback seguro para Int`() {
        assertEquals(
            1015L,
            CleanYourTvBridgeParser.resolveCompatibleVersionCode(
                rawValue = 1015L,
                defaultValue = 0L,
            ),
        )
        assertEquals(
            1011L,
            CleanYourTvBridgeParser.resolveCompatibleVersionCode(
                rawValue = 1011,
                defaultValue = 0L,
            ),
        )
        assertEquals(
            2004L,
            CleanYourTvBridgeParser.resolveCompatibleVersionCode(
                rawValue = null,
                longFallback = 2004L,
                intFallback = Int.MIN_VALUE,
                defaultValue = 0L,
            ),
        )
        assertEquals(
            1011L,
            CleanYourTvBridgeParser.resolveCompatibleVersionCode(
                rawValue = null,
                longFallback = Long.MIN_VALUE,
                intFallback = 1011,
                defaultValue = 0L,
            ),
        )
        assertEquals(
            99L,
            CleanYourTvBridgeParser.resolveCompatibleVersionCode(
                rawValue = null,
                longFallback = Long.MIN_VALUE,
                intFallback = Int.MIN_VALUE,
                defaultValue = 99L,
            ),
        )
    }

    @Test
    fun `readCompatibleVersionCode le Long sem chamar getInt e mantem fallback Int`() {
        var getIntCallsOnLong = 0
        val longValue = CleanYourTvBridgeParser.readCompatibleVersionCode(
            rawReader = { 1017L },
            longReader = { 1017L },
            intReader = {
                getIntCallsOnLong++
                1011
            },
            key = CleanYourTvBridgeContract.KEY_COMPANION_VERSION_CODE,
        )
        assertEquals(1017L, longValue)
        assertEquals("Long nunca pode invocar getInt", 0, getIntCallsOnLong)

        var getIntCallsOnRawInt = 0
        val rawIntValue = CleanYourTvBridgeParser.readCompatibleVersionCode(
            rawReader = { 1011 },
            longReader = { Long.MIN_VALUE },
            intReader = {
                getIntCallsOnRawInt++
                -1
            },
            key = CleanYourTvBridgeContract.KEY_COMPANION_VERSION_CODE,
        )
        assertEquals(1011L, rawIntValue)
        assertEquals("Inspeção de tipo Int dispensa getInt", 0, getIntCallsOnRawInt)

        var getIntCallsOnLongFallback = 0
        val longFallbackValue = CleanYourTvBridgeParser.readCompatibleVersionCode(
            rawReader = { null },
            longReader = { 2004L },
            intReader = {
                getIntCallsOnLongFallback++
                -1
            },
            key = CleanYourTvBridgeContract.KEY_COMPANION_VERSION_CODE,
        )
        assertEquals(2004L, longFallbackValue)
        assertEquals("Fallback Long não pode invocar getInt", 0, getIntCallsOnLongFallback)

        var getIntCallsOnLegacyInt = 0
        val legacyIntValue = CleanYourTvBridgeParser.readCompatibleVersionCode(
            rawReader = { null },
            longReader = { Long.MIN_VALUE },
            intReader = {
                getIntCallsOnLegacyInt++
                1011
            },
            key = CleanYourTvBridgeContract.KEY_COMPANION_VERSION_CODE,
        )
        assertEquals(1011L, legacyIntValue)
        assertEquals("Fallback Int legado chama getInt uma vez", 1, getIntCallsOnLegacyInt)

        val missingValue = CleanYourTvBridgeParser.readCompatibleVersionCode(
            rawReader = { null },
            longReader = { Long.MIN_VALUE },
            intReader = { -1 },
            key = CleanYourTvBridgeContract.KEY_COMPANION_VERSION_CODE,
            fallback = 77L,
        )
        assertEquals(77L, missingValue)

        val srcRoot = listOf(File("src"), File("app/src")).first { it.isDirectory }
        val contract = File(
            srcRoot,
            "github/java/io/pureg/launcher/feature/debloat/CleanYourTvBridgeContract.kt",
        ).readText()
        assertTrue(contract.contains("is Long -> return rawValue"))
        assertTrue(contract.contains("is Int -> return rawValue.toLong()"))
        assertTrue(contract.contains("if (asLong >= 0L) return asLong"))
        assertTrue(contract.contains("val asInt = intReader(key)"))
    }
}
