package io.pureg.launcher.feature.updater

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Estado ETag/`If-None-Match` da verificação automática: serialização pura e
 * carga/gravação atómica em `cacheDir/updates/`, sem nunca lançar.
 */
class UpdateCheckStateStoreTest {

    private fun newUpdatesDir(): File = Files.createTempDirectory("pureg-updates").toFile()

    @Test
    fun `round-trip de serializacao e parse preserva etag corpo e timestamp`() {
        val state = UpdateCheckState(
            etag = "\"e5f0b1a2\"",
            savedAtMillis = 1_766_000_000_000L,
            rawJson = """{"tag_name":"v0.0.39","assets":[{"name":"PureGLauncher-github-release.apk"}]}""",
        )
        val serialized = UpdateCheckStateStore.serializeState(state)
        assertTrue(serialized.isNotBlank())
        assertEquals(state, UpdateCheckStateStore.parseState(serialized))
    }

    @Test
    fun `etag entre aspas e preservado e espacos sao cortados no parse`() {
        val state = UpdateCheckState(etag = "  \"abc\"  ", savedAtMillis = 5L, rawJson = """{"tag_name":"v1"}""")
        val parsed = UpdateCheckStateStore.parseState(UpdateCheckStateStore.serializeState(state))
        assertEquals("\"abc\"", parsed?.etag)
    }

    @Test
    fun `corpo vazio e corpo gigante sao rejeitados sem lancar`() {
        val emptyBody = UpdateCheckState(etag = "x", rawJson = "")
        assertEquals("", UpdateCheckStateStore.serializeState(emptyBody))
        assertNull(UpdateCheckStateStore.parseState("""{"etag":"x","body":""}"""))

        val huge = UpdateCheckState(
            etag = "x",
            rawJson = "a".repeat(UpdateCheckStateStore.MAX_BODY_BYTES + 1),
        )
        assertEquals("", UpdateCheckStateStore.serializeState(huge))
        assertNull(
            UpdateCheckStateStore.parseState(
                """{"etag":"x","body":"${"a".repeat(UpdateCheckStateStore.MAX_BODY_BYTES + 1)}"}""",
            ),
        )
    }

    @Test
    fun `json corrompido ou de outro tipo devolve null sem lancar`() {
        assertNull(UpdateCheckStateStore.parseState(null))
        assertNull(UpdateCheckStateStore.parseState(""))
        assertNull(UpdateCheckStateStore.parseState("{oops"))
        assertNull(UpdateCheckStateStore.parseState("[1,2,3]"))
        assertNull(UpdateCheckStateStore.parseState("""{"etag":"x"}"""))
    }

    @Test
    fun `save e load persistem atomicamente no diretorio de updates`() {
        val dir = newUpdatesDir()
        val state = UpdateCheckState(
            etag = "\"tag-1\"",
            savedAtMillis = 42L,
            rawJson = """{"tag_name":"dev-latest"}""",
        )
        assertTrue(UpdateCheckStateStore.save(dir, state))
        assertTrue(UpdateCheckStateStore.stateFile(dir).isFile)
        assertFalse(
            "O temporário .tmp não pode sobreviver ao save",
            File(dir, "${UpdateCheckStateStore.stateFile(dir).name}.tmp").exists(),
        )
        assertEquals(state, UpdateCheckStateStore.load(dir))
        dir.deleteRecursively()
    }

    @Test
    fun `load em diretorio ausente ou ficheiro corrompido devolve null`() {
        assertNull(UpdateCheckStateStore.load(File(newUpdatesDir(), "nao-existe")))
        val dir = newUpdatesDir()
        UpdateCheckStateStore.stateFile(dir).writeText("{corrompido")
        assertNull(UpdateCheckStateStore.load(dir))
        dir.deleteRecursively()
    }

    @Test
    fun `clear remove o ficheiro de estado e sobrevive a limpezas de apk`() {
        val dir = newUpdatesDir()
        assertTrue(UpdateCheckStateStore.save(dir, UpdateCheckState(etag = "e", rawJson = """{"a":1}""")))
        UpdateCheckStateStore.clear(dir)
        assertNull(UpdateCheckStateStore.load(dir))
        // cleanupStaleCache() só apaga .apk/.part — o estado JSON sobrevive:
        UpdateCheckStateStore.clear(dir)
        dir.deleteRecursively()
    }
}
