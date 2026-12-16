package io.pureg.launcher.audit

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regressão do selo DEBUG (distinguir build de depuração na box):
 * - `DebugBadge` só compõe com `BuildConfig.DEBUG` e nunca é focável;
 * - texto a 12.sp (nunca abaixo do piso do Ciclo 2);
 * - rótulo "PureG Debug" só via placeholder do buildType debug (release intacto);
 * - overrides de ícone/banner só em `src/debug/res` (release sem vestígios).
 */
class DebugBadgeRegressionTest {

    private fun readMain(rel: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$rel"),
            File("src/main/java/io/pureg/launcher/$rel"),
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun `selo esta protegido por BuildConfig DEBUG e respeita 12sp`() {
        val badge = readMain("ui/components/DebugBadge.kt")
        assertTrue(badge.contains("if (!BuildConfig.DEBUG) return"))
        assertTrue("texto do selo a 12.sp", badge.contains("fontSize = 12.sp"))
        assertFalse("nunca abaixo de 12.sp", badge.contains("fontSize = 9.sp") || badge.contains("fontSize = 11.sp"))
        assertTrue(badge.contains("scheme.debugBadgeBg"))
        assertTrue(readMain("ui/theme/ThemeSpec.kt").contains("0xFFF59E0B"))
        assertFalse("selo nunca focavel/clicavel", badge.contains(".clickable(") || badge.contains(".focusable("))
        assertFalse(badge.contains("focusRequester("))
    }

    @Test
    fun `selo aparece na TopBar direita e no painel esquerdo de Definicoes`() {
        assertTrue(readMain("ui/navigation/TopNavigationBar.kt").contains("DebugBadge()"))
        assertTrue(readMain("ui/screens/settings/HomeLivePreviewPane.kt").contains("DebugBadge(showVersion = true)"))
    }

    private fun locate(vararg candidates: String): File =
        candidates.map { File(it) }.first { it.isFile }

    @Test
    fun `rotulo PureG Debug so no buildType debug com release intacto`() {
        val gradle = locate("app/build.gradle.kts", "build.gradle.kts").readText()
        assertTrue(gradle.contains("manifestPlaceholders[\"appLabel\"] = \"PureG Debug\""))
        assertTrue(gradle.contains("manifestPlaceholders[\"appLabel\"] = \"@string/app_name\""))
        val manifest = locate("app/src/main/AndroidManifest.xml", "src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android:label=\"\${appLabel}\""))
        // Nome oficial intacto nos recursos (i18n não tocada por esta passagem).
        val strings = locate("app/src/main/res/values/strings.xml", "src/main/res/values/strings.xml").readText()
        assertTrue(strings.contains("name=\"app_name\">PureG Launcher<"))
    }

    @Test
    fun `icones e banner debug vivem so em src debug`() {
        val dbgBg = locate("app/src/debug/res/drawable/ic_launcher_background.xml", "src/debug/res/drawable/ic_launcher_background.xml")
        val dbgBanner = locate("app/src/debug/res/drawable-xhdpi/tv_banner.png", "src/debug/res/drawable-xhdpi/tv_banner.png")
        val dbgIcon = locate("app/src/debug/res/mipmap-anydpi-v26/ic_launcher.xml", "src/debug/res/mipmap-anydpi-v26/ic_launcher.xml")
        assertTrue(dbgBg.isFile)
        assertTrue(dbgBanner.isFile)
        assertTrue(dbgIcon.isFile)
        val bg = dbgBg.readText()
        assertTrue("faixa ambar F59E0B no fundo debug", bg.contains("#FFF59E0B"))
        // Release não pode conter a faixa ambar (recurso partilhado limpo).
        val releaseBg = locate("app/src/main/res/drawable/ic_launcher_background.xml", "src/main/res/drawable/ic_launcher_background.xml").readText()
        assertFalse(releaseBg.contains("F59E0B"))
    }
}
