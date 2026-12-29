package io.pureg.launcher.audit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regressão da remoção total da grelha dot-matrix e da densidade de pontos no tema Nothing
 * (Launcher): todos os ecrãs usam fundos sólidos mate, divisorias `1.dp` e pontos funcionais
 * individuais; a chave legada `nothing_dot_density` no DataStore é ignorada com segurança.
 */
class NothingDotMatrixRemovalTest {

    private fun mainSources(): List<File> {
        val roots = listOf(File("app/src/main/java"), File("src/main/java"))
        return roots.first { it.isDirectory }.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()
    }

    @Test
    fun `nenhum ecra mantem grelha dot-matrix ou densidade de pontos`() {
        val forbidden = listOf(
            "nothingDotMatrixBackground",
            "nothingPanelDotGrid",
            "NothingDotDensity",
            "nothingDotDensity",
            "resolveNothingDotGridSpec",
            "NothingDotGridSpec",
            "LocalPureGThemeMode",
            "PureGThemeModeState",
        )
        val offenders = mainSources().flatMap { file ->
            val text = file.readText()
            forbidden.filter { token -> text.contains(token) }.map { "${file.path}:$it" }
        }
        assertTrue("Símbolos de grelha/densidade ainda presentes: $offenders", offenders.isEmpty())
    }

    @Test
    fun `strings de densidade removidas em todos os 43 locales e fundos mate preservados`() {
        val resRoot = listOf(File("app/src/main/res"), File("src/main/res"))
            .first { it.isDirectory }
        val localeFiles = resRoot.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("values") }
            ?.map { File(it, "strings.xml") }
            ?.filter { it.isFile }
            ?: emptyList()
        assertEquals(43, localeFiles.size)
        for (file in localeFiles) {
            val text = file.readText()
            assertFalse(
                "Chaves de densidade órfãs em ${file.path}",
                text.contains("settings_nothing_density_"),
            )
        }

        val nothingTokens = mainSources().first { it.name == "NothingTokens.kt" }.readText()
        val nothingSettings = mainSources().first { it.name == "NothingSettingsScreen.kt" }.readText()
        assertTrue("Divisórias devem permanecer 1.dp", nothingSettings.contains("BorderStroke(1.dp"))
        assertTrue("Pontos funcionais individuais devem permanecer", nothingTokens.contains("DotIndicator"))
    }

    @Test
    fun `preferencia legada nothing_dot_density e ignorada com seguranca no DataStore`() {
        val repo = mainSources().first { it.name == "LauncherPreferencesRepository.kt" }.readText()
        assertFalse(repo.contains("stringPreferencesKey(\"nothing_dot_density\")"))
        assertFalse(repo.contains("setNothingDotDensity"))
        assertTrue(
            "A chave legada deve continuar documentada como ignorada",
            repo.contains("nothing_dot_density"),
        )
        val prefsFile = mainSources().first { it.name == "LauncherPreferences.kt" }.readText()
        assertFalse(prefsFile.contains("nothingDotDensity"))
        assertTrue(prefsFile.contains("nothingDotMatrixClockEnabled"))
    }
}
