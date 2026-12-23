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
    fun `parser seleciona o asset exato das releases assinadas pelo workflow`() {
        // Release oficial (release.yml): PureGLauncher-github-release.apk + SHA256SUMS.
        val oficialJson = """
            {
              "tag_name": "v0.0.39",
              "name": "PureG Launcher 0.0.39",
              "published_at": "2026-12-17T10:00:00Z",
              "body": "Notas da release",
              "assets": [
                {
                  "name": "PureGLauncher-github-release.apk",
                  "url": "https://api.github.com/repos/Exemplo/PureGLauncher/releases/assets/201",
                  "size": 17120000,
                  "content_type": "application/vnd.android.package-archive"
                },
                {
                  "name": "SHA256SUMS",
                  "url": "https://api.github.com/repos/Exemplo/PureGLauncher/releases/assets/202",
                  "size": 120,
                  "content_type": "text/plain"
                }
              ]
            }
        """.trimIndent()
        val oficial = GitHubReleaseParser.parseLatestRelease(oficialJson)
        assertNotNull(oficial)
        assertEquals("PureGLauncher-github-release.apk", oficial?.apkAsset?.name)
        assertNotNull("Asset SHA256SUMS deve ficar associado ao APK", oficial?.apkAsset?.checksumUrl)

        // Pre-release dev-latest (build.yml): debug e release juntos — prefere release.
        val devLatestJson = """
            {
              "tag_name": "dev-latest",
              "assets": [
                {
                  "name": "app-github-debug.apk",
                  "url": "https://api.github.com/repos/Exemplo/PureGLauncher/releases/assets/301",
                  "size": 17000000
                },
                {
                  "name": "app-github-release.apk",
                  "url": "https://api.github.com/repos/Exemplo/PureGLauncher/releases/assets/302",
                  "size": 17100000
                }
              ]
            }
        """.trimIndent()
        val devLatest = GitHubReleaseParser.parseLatestRelease(devLatestJson)
        assertNotNull(devLatest)
        assertEquals("app-github-release.apk", devLatest?.apkAsset?.name)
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
    fun `comparador de versoes ancora regex no inicio e trata pre-lancamentos corretamente`() {
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.3-debloat", "v1.0.4"))
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.4-rc1", "1.0.4"))
        assertEquals(false, GitHubVersionComparator.isRemoteNewer("1.0.4", "v1.0.4-rc2"))
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.4-alpha1", "1.0.4-beta1"))
        // Regex ancorada ao início após v/V opcional: prefixos arbitrários não extraem versão falsa
        assertEquals("", GitHubVersionComparator.normalizeVersion("release-2026"))
        assertEquals("", GitHubVersionComparator.normalizeVersion("dev-latest-2"))
        assertEquals("1.0.0.3", GitHubVersionComparator.normalizeVersion("V1.0.0.3"))
        assertFalse(GitHubVersionComparator.isRemoteNewer("1.0.0.2", "release-9999"))
    }

    @Test
    fun `comparador de versoes suporta versoes de 4 segmentos como v1_0_0_1`() {
        assertEquals(listOf(1, 0, 0, 1), GitHubVersionComparator.parseSegments("v1.0.0.1"))
        assertTrue(GitHubVersionComparator.isRemoteNewer("0.1.4", "v1.0.0.1"))
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.0.1", "v1.0.0.2"))
        assertTrue(GitHubVersionComparator.isRemoteNewer("1.0.0.1", "1.0.1.0"))
        assertFalse(GitHubVersionComparator.isRemoteNewer("1.0.0.1", "v1.0.0.1"))
        assertFalse(GitHubVersionComparator.isRemoteNewer("1.0.0.1", "v1.0.0"))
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

    // ------------------------------------------------------------------ digest da API
    // A API de Releases do GitHub expõe o SHA-256 de cada asset no campo `digest`
    // (formato `sha256:<hex>`), preenchido pelo próprio GitHub no upload. Isso permite
    // validar o download sem depender de hashes escritos nas notas nem do asset
    // SHA256SUMS — e sem fail-closed quando esse campo está ausente (releases antigas).

    @Test
    fun `extractDigestSha256 aceita sha256 com prefixo e hex puro`() {
        val hex64 = "a".repeat(64)
        assertEquals(hex64, GitHubReleaseParser.extractDigestSha256("sha256:$hex64"))
        assertEquals(hex64, GitHubReleaseParser.extractDigestSha256("SHA256:${"A".repeat(64)}"))
        assertEquals(hex64, GitHubReleaseParser.extractDigestSha256(hex64))
        assertEquals(hex64, GitHubReleaseParser.extractDigestSha256("  sha256:$hex64  "))
    }

    @Test
    fun `extractDigestSha256 rejeita valores invalidos sem lancar`() {
        assertNull(GitHubReleaseParser.extractDigestSha256(null))
        assertNull(GitHubReleaseParser.extractDigestSha256(""))
        assertNull(GitHubReleaseParser.extractDigestSha256("   "))
        assertNull(GitHubReleaseParser.extractDigestSha256("md5:${"a".repeat(32)}"))
        assertNull(GitHubReleaseParser.extractDigestSha256("sha1:${"a".repeat(40)}"))
        assertNull(GitHubReleaseParser.extractDigestSha256("sha256:${"g".repeat(64)}"))
        assertNull(GitHubReleaseParser.extractDigestSha256("sha256:curto"))
        assertNull(GitHubReleaseParser.extractDigestSha256("sha256:"))
    }

    @Test
    fun `parser usa o digest da API como hash esperado prioritario`() {
        val apiHash = "c".repeat(64)
        val notesHash = "d".repeat(64)
        val json = """
            {
              "tag_name": "v2.0.0",
              "name": "PureG Launcher v2.0.0",
              "published_at": "2026-01-01T00:00:00Z",
              "body": "Checksums:\n$notesHash  PureGLauncher-github-release.apk",
              "assets": [
                {
                  "name": "PureGLauncher-github-release.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/501",
                  "size": 2100000,
                  "content_type": "application/vnd.android.package-archive",
                  "digest": "sha256:$apiHash"
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseLatestRelease(json)
        assertNotNull(parsed)
        // O digest da API (fonte do GitHub) tem prioridade sobre o hash das notas.
        assertEquals(apiHash, parsed?.apkAsset?.expectedSha256)
    }

    @Test
    fun `parser cai para as notas quando a API nao expoe digest`() {
        val notesHash = "e".repeat(64)
        val json = """
            {
              "tag_name": "v1.9.0",
              "body": "$notesHash  PureGLauncher-github-release.apk",
              "assets": [
                {
                  "name": "PureGLauncher-github-release.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/502",
                  "size": 2100000
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseLatestRelease(json)
        assertNotNull(parsed)
        assertEquals(notesHash, parsed?.apkAsset?.expectedSha256)
    }

    @Test
    fun `sem digest nem notas o hash fica nulo e o update nao e bloqueado`() {
        val json = """
            {
              "tag_name": "v1.8.0",
              "body": "Notas sem qualquer hash",
              "assets": [
                {
                  "name": "PureGLauncher-github-release.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/503",
                  "size": 2100000
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseLatestRelease(json)
        assertNotNull(parsed)
        // Ausente => null (download prossegue; integridade pelo certificado no instalador).
        assertNull(parsed?.apkAsset?.expectedSha256)
    }

    @Test
    fun `fingerprint de release esta fixada e bem formada`() {
        val fp = ApkSelfInstaller.RELEASE_CERT_SHA256_HEX
        assertEquals(64, fp.length)
        assertTrue(fp.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(
            "9b0e8fd9e0d158232584200b66a6d8498e605968112e2d3472e0269adc323263",
            fp,
        )
    }

    @Test
    fun `parser filtra APK debug quando allowDebugFallback e falso`() {
        val debugOnlyJson = """
            {
              "tag_name": "v1.0.0.3",
              "body": "Debug build",
              "assets": [
                {
                  "name": "PureGLauncher-github-debug.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/701",
                  "size": 15000000
                }
              ]
            }
        """.trimIndent()
        assertNull(GitHubReleaseParser.parseLatestRelease(debugOnlyJson, allowDebugFallback = false))
        assertNotNull(GitHubReleaseParser.parseLatestRelease(debugOnlyJson, allowDebugFallback = true))
    }

    @Test
    fun `extractReadableReleaseNotes remove seccao tecnica SHA-256 e preserva novidades`() {
        val rawBody = """
            ## PureG Launcher 1.0.0.3

            - Melhorias no foco D-Pad
            - **Correções** de contraste Dia/Noite

            ### Hashes SHA-256

            ```
            aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa  PureGLauncher-github-release.apk
            ```

            O atualizador integrado verifica o hash deste ficheiro antes de instalar.
        """.trimIndent()

        val cleaned = GitHubReleaseParser.extractReadableReleaseNotes(rawBody)
        assertTrue(cleaned.contains("• Melhorias no foco D-Pad"))
        assertTrue(cleaned.contains("• Correções de contraste Dia/Noite"))
        assertFalse(cleaned.contains("Hashes SHA-256"))
        assertFalse(cleaned.contains("aaaaaaaaaaaaaaaa"))
        assertFalse(cleaned.contains("verifica o hash deste ficheiro"))
    }

    @Test
    fun `parseReadableReleaseNoteEntries limpa markdown links italico backticks e separa titulo dos topicos`() {
        val rawBody = """
            ## PureG Launcher 1.0.0.11

            ### Renderização Lunar Refinada
            - **Halo lunar curto:** reduzido com `sky_mask.webp` e *contraste natural* — ver [notas completas](https://example.com/notas).
            - Melhoria simples com _texto suave_ e identificador `pureg_launcher` intacto.

            ### Hashes SHA-256
            ```
            bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb  PureGLauncher-github-release.apk
            ```
        """.trimIndent()

        val entries = GitHubReleaseParser.parseReadableReleaseNoteEntries(rawBody)
        assertEquals(3, entries.size)
        assertEquals(
            GitHubReleaseParser.ReleaseNoteEntry.Heading("Renderização Lunar Refinada"),
            entries[0],
        )
        assertEquals(
            GitHubReleaseParser.ReleaseNoteEntry.Bullet(
                lead = "Halo lunar curto",
                text = "reduzido com sky_mask.webp e contraste natural — ver notas completas.",
            ),
            entries[1],
        )
        assertEquals(
            GitHubReleaseParser.ReleaseNoteEntry.Bullet(
                lead = null,
                text = "Melhoria simples com texto suave e identificador pureg_launcher intacto.",
            ),
            entries[2],
        )

        val flattened = GitHubReleaseParser.extractReadableReleaseNotes(rawBody)
        assertFalse(flattened.contains("```"))
        assertFalse(flattened.contains("**"))
        assertFalse(flattened.contains("`"))
        assertFalse(flattened.contains("https://example.com"))
        assertFalse(flattened.contains("Hashes SHA-256"))
    }

    @Test
    fun `parseReadableReleaseNoteEntries devolve lista vazia quando so ha cabecalho e SHA-256`() {
        assertTrue(GitHubReleaseParser.parseReadableReleaseNoteEntries("").isEmpty())
        assertTrue(GitHubReleaseParser.parseReadableReleaseNoteEntries("   \n\n  ").isEmpty())

        val shaOnly = """
            ## PureG Launcher 1.0.0.11

            ### Hashes SHA-256

            ```
            28c7279efd8366aa5d7ed2ec192d50af15f0ef75443c220a66743bb655e3a610  PureGLauncher-github-release.apk
            ```

            O atualizador integrado verifica o hash deste ficheiro antes de instalar.
        """.trimIndent()

        assertTrue(GitHubReleaseParser.parseReadableReleaseNoteEntries(shaOnly).isEmpty())
        assertEquals("", GitHubReleaseParser.extractReadableReleaseNotes(shaOnly))
    }

    @Test
    fun `parseReadableReleaseNoteEntries suporta notas longas mantendo ordem e todas as seccoes`() {
        val rawLong = buildString {
            appendLine("## PureG Launcher 1.0.0.99")
            for (section in 1..4) {
                appendLine()
                appendLine("### Secção $section")
                for (item in 1..5) {
                    appendLine("- **Item $section.$item:** descrição limpa para leitura confortável na TV.")
                }
            }
        }

        val entries = GitHubReleaseParser.parseReadableReleaseNoteEntries(rawLong)
        assertEquals(24, entries.size)
        assertEquals(
            GitHubReleaseParser.ReleaseNoteEntry.Heading("Secção 1"),
            entries.first(),
        )
        assertEquals(
            GitHubReleaseParser.ReleaseNoteEntry.Bullet(
                lead = "Item 4.5",
                text = "descrição limpa para leitura confortável na TV.",
            ),
            entries.last(),
        )
    }

    @Test
    fun `resolveExpectedSha256 falha fechado em erro de rede quando checksumUrl existe`() {
        val client = GitHubReleaseClient()
        val assetWithChecksum = GitHubReleaseAsset(
            name = "PureGLauncher-github-release.apk",
            apiUrl = "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/801",
            sizeBytes = 10_000_000L,
            contentType = "application/vnd.android.package-archive",
            expectedSha256 = null,
            checksumUrl = "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/802",
        )

        val failedLookup = client.resolveExpectedSha256(
            asset = assetWithChecksum,
            token = null,
            checksumFetcher = { _, _ -> Result.failure(java.io.IOException("SocketTimeout")) },
        )
        assertTrue(failedLookup is GitHubReleaseClient.ChecksumLookupResult.NetworkOrIoError)

        val validHash = "f".repeat(64)
        val okLookup = client.resolveExpectedSha256(
            asset = assetWithChecksum,
            token = null,
            checksumFetcher = { _, _ -> Result.success("$validHash  PureGLauncher-github-release.apk\n") },
        )
        assertEquals(GitHubReleaseClient.ChecksumLookupResult.Found(validHash), okLookup)
    }
}
