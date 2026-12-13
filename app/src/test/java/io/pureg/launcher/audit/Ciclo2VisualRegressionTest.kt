package io.pureg.launcher.audit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regressões do Ciclo 2 (Auditoria 3):
 * - badge de notificações ≥12.sp em cápsula (nunca 9.sp/círculo 14.dp);
 * - migração dos 4 diálogos para o host comum (glass+scheme, safe-area 48.dp);
 * - ausência de `keyCode=` visível no Remap; versão localizada (sem concatenação);
 * - Glass Dia com tinta escura+halo; Cristal Noite com par claro sobre sheet;
 * - tipografia PureG com bodySmall/labelSmall ≥12.sp; paletas sem escalas órfãs;
 * - pt-PT sem formas "você" residuais nas chaves revistas.
 */
class Ciclo2VisualRegressionTest {

    private fun read(rel: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$rel"),
            File("src/main/java/io/pureg/launcher/$rel"),
            File("app/src/github/java/io/pureg/launcher/$rel"),
        )
        return candidates.first { it.isFile }.readText()
    }

    private fun readGithub(rel: String): String {
        val candidates = listOf(
            File("app/src/github/java/io/pureg/launcher/$rel"),
            File("src/github/java/io/pureg/launcher/$rel"),
        )
        return candidates.first { it.isFile }.readText()
    }

    private fun readStrings(locale: String): String {
        val candidates = listOf(
            File("app/src/main/res/$locale/strings.xml"),
            File("src/main/res/$locale/strings.xml"),
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun `badge de notificacoes usa 12sp em capsula e nao circulo 9sp`() {
        val topBar = read("ui/navigation/TopNavigationBar.kt")
        assertTrue(topBar.contains("fontSize = 12.sp"))
        assertFalse("não pode continuar 9.sp", topBar.contains("fontSize = 9.sp"))
        assertFalse("não pode continuar círculo fixo 14.dp", topBar.contains(".size(14.dp)\n                        .background(scheme.error, CircleShape)"))
        assertTrue(topBar.contains("defaultMinSize(minWidth = 22.dp"))
    }

    @Test
    fun `nenhum texto abaixo de 12sp em todo o projeto`() {
        var found = ""
        File("app/src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" && !it.path.contains("Ciclo2VisualRegressionTest") }
            .forEach { f ->
                val t = f.readText()
                Regex("fontSize\\s*=\\s*([0-9.]+)\\.sp").findAll(t).forEach { m ->
                    if (m.groupValues[1].toDouble() < 12.0) {
                        found += "${f.name}:${t.take(m.range.first).count { it == '\n' } + 1} ${m.value}\n"
                    }
                }
            }
        assertEquals("textos <12.sp encontrados:\n$found", "", found)
    }

    @Test
    fun `quatro dialogos migrados para o host comum`() {
        for (rel in listOf(
            "ui/components/RemoteRemapDialog.kt",
            "ui/components/SelectFavoritesDialog.kt",
            "ui/components/GlobalSearchDialog.kt",
        )) {
            val src = read(rel)
            assertTrue("$rel deve usar PureGGlassDialogSurface", src.contains("PureGGlassDialogSurface"))
        }
        val updater = readGithub("ui/components/GitHubUpdaterDialog.kt")
        assertTrue("GitHubUpdaterDialog deve usar PureGGlassDialogSurface", updater.contains("PureGGlassDialogSurface"))
        assertTrue(updater.contains("LocalPureGVisualScheme"))
        // SelectFavorites: safe-area 48 (nunca 44) e sem scrim manual
        val fav = read("ui/components/SelectFavoritesDialog.kt")
        assertTrue(fav.contains("padding(horizontal = 48.dp"))
        assertFalse(fav.contains("padding(horizontal = 44.dp"))
        assertFalse(fav.contains("Scrim.copy(alpha = 0.52f)"))
        // RemoteRemap: sem scrim manual
        assertFalse(read("ui/components/RemoteRemapDialog.kt").contains("Scrim.copy(alpha = 0.52f)"))
    }

    @Test
    fun `sem keyCode visivel no Remap e versao localizada`() {
        assertFalse(read("ui/components/RemoteRemapDialog.kt").contains("\"keyCode="))
        for (rel in listOf("ui/screens/SettingsScreen.kt", "ui/about/AboutSettingsPane.kt", "ui/about/AboutSettingsModal.kt")) {
            assertFalse("$rel não pode concatenar versão hardcoded", read(rel).contains("\"v\${BuildConfig.VERSION_NAME}\""))
        }
        assertTrue(readStrings("values").contains("app_version_format"))
        assertTrue(readStrings("values-pt-rPT").contains("app_version_format"))
    }

    @Test
    fun `Glass Dia usa tinta escura com halo e Cristal Noite usa par claro`() {
        val colors = read("ui/theme/Color.kt")
        // Glass Dia: tinta escura do WallpaperText + halo no TextShadow/backdrop.
        assertTrue(colors.contains("activeTheme == MenuThemeMode.LIQUID_GLASS && activeGlassDayPeriod == DayPeriod.DAY"))
        assertTrue(colors.contains("Color(0xFF14161B)"))
        assertTrue(colors.contains("isGlassDayForWallpaperText()"))
        // Cristal Noite: folha escura translúcida (par com texto claro onSurface do perfil).
        val spec = read("ui/theme/ThemeSpec.kt")
        assertTrue(spec.contains("GLASS_CRISTAL && !isDay"))
    }

    @Test
    fun `tipografia PureG define pequenos de 12sp ou mais e paletas sem escalas orfas`() {
        val type = read("ui/theme/Type.kt")
        assertTrue(type.contains("bodySmall = TextStyle("))
        assertTrue(type.contains("labelSmall = TextStyle("))
        for (rel in listOf("ui/theme/GlassPalette.kt", "ui/theme/MaterialPalette.kt", "ui/theme/NothingPalette.kt")) {
            assertFalse("$rel sem focusScale orfao", read(rel).contains("focusScaleCard"))
        }
    }

    @Test
    fun `raios 12 e 14 literais fora dos dialogos migrados`() {
        for (rel in listOf(
            "ui/components/AppContextMenuDialog.kt",
            "ui/components/LanguageSelectorDialog.kt",
            "ui/components/RemoteRemapDialog.kt",
            "ui/components/SelectFavoritesDialog.kt",
        )) {
            val src = read(rel)
            assertFalse("$rel sem RoundedCornerShape(14.dp)", src.contains("RoundedCornerShape(14.dp)"))
            assertFalse("$rel sem RoundedCornerShape(12.dp)", src.contains("RoundedCornerShape(12.dp)"))
        }
    }

    @Test
    fun `pt-PT sem voce residual nas chaves revistas e sem jargao cru`() {
        val pt = readStrings("values-pt-rPT")
        for (forbidden in listOf(
            "Introduza um endereço",
            "Abra Aplicações e mantenha",
            "Prima OK longo",
            "limpe os dados da app",
            "READ_TV_LISTINGS concedida",
            "READ_TV_LISTINGS em falta",
            "(401/403)",
        )) {
            assertFalse("pt-PT não pode conter: $forbidden", pt.contains(forbidden))
        }
        assertTrue(pt.contains("Introduz um endereço"))
        assertTrue(pt.contains("Prime OK longo"))
    }
}
