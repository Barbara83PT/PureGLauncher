package io.pureg.launcher.feature.updater

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class GitHubUpdaterTest {

    @Test
    fun `comparador de versões reconhece v1_1_0 superior a 1_0_0-debloat`() {
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.0-debloat", "v1.1.0"))
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.0-debloat", "1.0.1"))
        assertFalse(GitHubVersionComparator.isRemoteNewer("1.0.0-debloat", "v1.0.0"))
        assertFalse(GitHubVersionComparator.isRemoteNewer("1.2.0-debloat", "v1.1.9"))
    }

    @Test
    fun `validador e normalizador de repositório tratam URLs completos e rejeitam caminhos inválidos`() {
        assertTrue(GitHubVersionComparator.isValidRepoSlug("Barbara83PT/PureGLauncher"))
        assertFalse(GitHubVersionComparator.isValidRepoSlug("https://github.com/a/b"))
        assertFalse(GitHubVersionComparator.isValidRepoSlug("../a/b"))
        assertFalse(GitHubVersionComparator.isValidRepoSlug("apenas-um-segmento"))

        assertEquals(
            "Barbara83PT/PureGLauncher",
            GitHubVersionComparator.normalizeRepoSlug("https://github.com/Barbara83PT/PureGLauncher.git"),
        )
        assertEquals(
            "Barbara83PT/PureGLauncher",
            GitHubVersionComparator.normalizeRepoSlug("https://github.com/Barbara83PT/PureGLauncher/releases/tag/v1.0.0"),
        )
        assertEquals(
            "owner-ex/repo-ex",
            GitHubVersionComparator.normalizeRepoSlug("git@github.com:owner-ex/repo-ex.git"),
        )
    }

    @Test
    fun `parser de release e lista ignoram drafts, escolhem APK oficial da launcher e extraem SHA-256`() {
        val stdHash = "1111111111111111111111111111111111111111111111111111111111111111"
        val debHash = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val json = """
            {
              "tag_name": "v1.3.6",
              "name": "PureG Launcher v1.3.6",
              "published_at": "2026-12-01T02:00:00Z",
              "body": "Checksums:\n$stdHash  PureGLauncher-v1.3.6-standard.apk\n$debHash  PureGLauncher-v1.3.6-debloat.apk",
              "assets": [
                {
                  "name": "PureGLauncher-v1.3.6-debloat.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/102",
                  "size": 9800000,
                  "content_type": "application/vnd.android.package-archive"
                },
                {
                  "name": "PureGLauncher-v1.3.6-standard.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/101",
                  "size": 1700000,
                  "content_type": "application/vnd.android.package-archive"
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseLatestRelease(json)
        assertNotNull(parsed)
        assertEquals("v1.3.6", parsed?.tagName)
        assertEquals("PureGLauncher-v1.3.6-standard.apk", parsed?.apkAsset?.name)
        assertEquals(stdHash, parsed?.apkAsset?.expectedSha256)

        val listJson = """
            [
              {
                "tag_name": "v9.9.9-draft",
                "draft": true,
                "assets": [
                  {
                    "name": "PureGLauncher-v9.9.9-standard.apk",
                    "url": "https://api.github.com/repos/Exemplo/App/releases/assets/999"
                  }
                ]
              },
              $json
            ]
        """.trimIndent()
        val fromList = GitHubReleaseParser.parseReleasesList(listJson)
        assertNotNull(fromList)
        assertEquals("v1.3.6", fromList?.tagName)
    }

    @Test
    fun `parser ignora release quando existe apenas APK debloat ou unsigned`() {
        val json = """
            {
              "tag_name": "v1.3.6",
              "body": "",
              "assets": [
                {
                  "name": "PureGLauncher-v1.3.6-debloat.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/101",
                  "size": 1700000
                },
                {
                  "name": "PureGLauncher-v1.3.6-standard-unsigned.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/102",
                  "size": 1700000
                }
              ]
            }
        """.trimIndent()

        assertNull(GitHubReleaseParser.parseLatestRelease(json))
    }

    @Test
    fun `parser associa o asset SHA256SUMS e extrai o hash por nome de ficheiro`() {
        val json = """
            {
              "tag_name": "v1.4.0",
              "body": "Notas sem hash no corpo",
              "assets": [
                {
                  "name": "PureGLauncher-github-release.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/201",
                  "size": 2100000
                },
                {
                  "name": "SHA256SUMS",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/202",
                  "size": 200
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseLatestRelease(json)
        assertNotNull(parsed)
        assertEquals("PureGLauncher-github-release.apk", parsed?.apkAsset?.name)
        assertEquals(
            "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/202",
            parsed?.apkAsset?.checksumUrl,
        )
        assertNull(parsed?.apkAsset?.expectedSha256)

        val checksumFile = """
            aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa  PureGLauncher-github-release.apk
            bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb  PureGLauncher-playStore-release.apk
        """.trimIndent()
        assertEquals(
            "a".repeat(64),
            GitHubReleaseParser.extractSha256FromChecksumFile(
                checksumFile,
                "PureGLauncher-github-release.apk",
            ),
        )
        assertEquals(
            "b".repeat(64),
            GitHubReleaseParser.extractSha256FromChecksumFile(
                checksumFile,
                "dist/PureGLauncher-playStore-release.apk",
            ),
        )
        assertNull(
            GitHubReleaseParser.extractSha256FromChecksumFile(
                checksumFile,
                "OutroApk.apk",
            ),
        )
    }

    @Test
    fun `sanitização e mascaramento de token removem prefixos, aspas e quebras de linha`() {
        assertEquals("", GitHubTokenVault.maskToken(null))
        assertEquals("tok_abc_1234", GitHubTokenVault.sanitizeToken("  \"Bearer tok_abc_\n1234\"  "))
        assertEquals("tok_xyz_9999", GitHubTokenVault.sanitizeToken("token tok_xyz_9999"))
        assertEquals("••••wxyz", GitHubTokenVault.maskToken("tok_exemplo_1234_wxyz"))
        assertEquals("••••", GitHubTokenVault.maskToken("abcd"))

        val form = LocalTokenBridgeServer.parseFormBody("pin=123456&token=tok_exemplo%2Babc")
        assertEquals("123456", form["pin"])
        assertEquals("tok_exemplo+abc", form["token"])
    }

    @Test
    fun `ponte Wi-Fi aceita GET, favicon e POST com PIN mesmo com socket preconnect ocioso`() {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val receivedToken = AtomicReference<String?>(null)
        val tokenLatch = CountDownLatch(1)
        val server = LocalTokenBridgeServer(
            scope = testScope,
            onTokenReceived = { token ->
                receivedToken.set(token)
                tokenLatch.countDown()
                LocalTokenBridgeServer.SubmitResult(accepted = true, detail = "v1.0.1")
            },
            onBridgeStopped = {},
        )

        val copy = LocalTokenBridgeServer.BridgeUiCopy(
            pageTitle = "PureG Test",
            pageSubtitle = "Subtitle",
            pinLabel = "PIN",
            tokenLabel = "Token",
            submitLabel = "Save",
            successMessage = "OK",
            invalidPinMessage = "Invalid PIN",
            emptyTokenMessage = "Empty",
            saveFailedMessageFormat = "Failed: %1\$s",
        )

        val info = server.start(copy)
        assertNotNull(info)
        val port = info!!.port
        val idlePreconnect = Socket("127.0.0.1", port)

        try {
            val faviconConn = (URL("http://127.0.0.1:$port/favicon.ico").openConnection() as HttpURLConnection)
            assertEquals(204, faviconConn.responseCode)
            faviconConn.disconnect()

            val getConn = (URL("http://127.0.0.1:$port/").openConnection() as HttpURLConnection)
            assertEquals(200, getConn.responseCode)
            val html = getConn.inputStream.bufferedReader().use { it.readText() }
            assertTrue(html.contains("PureG Test"))
            getConn.disconnect()

            val postConn = (URL("http://127.0.0.1:$port/submit").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            postConn.outputStream.use {
                it.write("pin=${info.pinCode}&token=Bearer+tok_ponte_wifi_1234".toByteArray(Charsets.UTF_8))
            }
            assertEquals(200, postConn.responseCode)
            postConn.disconnect()

            assertTrue(tokenLatch.await(3, TimeUnit.SECONDS))
            assertEquals("tok_ponte_wifi_1234", receivedToken.get())
        } finally {
            runCatching { idlePreconnect.close() }
            server.stop()
            testScope.cancel()
        }
    }

    @Test
    fun `comparador de versoes trata prefixo debloat e pre-lancamentos corretamente`() {
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.3-debloat", "debloat-v1.0.4"))
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.4-rc1", "1.0.4"))
        assertEquals(false, GitHubVersionComparator.isRemoteNewer("1.0.4", "v1.0.4-rc2"))
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.4-alpha1", "1.0.4-beta1"))
    }

    @Test
    fun `parser ignora pre-releases e prefere APK release em vez de debug ou unsigned`() {
        val json = """
            [
              {
                "tag_name": "v1.0.9-rc1",
                "prerelease": true,
                "draft": false,
                "body": "",
                "assets": [
                  {
                    "name": "PureGLauncher-v1.0.9-rc1-standard.apk",
                    "url": "https://api.github.com/repos/exemplo/projeto-exemplo/releases/assets/901",
                    "size": 1900000
                  }
                ]
              },
              {
                "tag_name": "v1.0.4",
                "prerelease": false,
                "draft": false,
                "body": "",
                "assets": [
                  {
                    "name": "PureGLauncher-v1.0.4-standard-debug.apk",
                    "url": "https://api.github.com/repos/exemplo/projeto-exemplo/releases/assets/401",
                    "size": 2100000
                  },
                  {
                    "name": "PureGLauncher-v1.0.4-standard-unsigned.apk",
                    "url": "https://api.github.com/repos/exemplo/projeto-exemplo/releases/assets/402",
                    "size": 1800000
                  },
                  {
                    "name": "PureGLauncher-v1.0.4-standard.apk",
                    "url": "https://api.github.com/repos/exemplo/projeto-exemplo/releases/assets/403",
                    "size": 1850000
                  }
                ]
              }
            ]
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseReleasesList(json)
        assertNotNull(parsed)
        assertEquals("v1.0.4", parsed!!.tagName)
        assertEquals("PureGLauncher-v1.0.4-standard.apk", parsed.apkAsset.name)
    }
}
