package io.pureg.launcher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OnboardingPhase3ContractTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun `assistente de 3 passos usa esqueleto unico sem loop de 12 frames nem cores literais`() {
        val s = readSource("ui/components/OnboardingSetupDialog.kt")
        assertEquals(3, OnboardingNavigationPolicy.TOTAL_STEPS)
        assertFalse("hack repeat(12) eliminado", s.contains("repeat(12)"))
        assertFalse("withFrameNanos eliminado", s.contains("withFrameNanos"))
        assertFalse("mutableMapOf<String, FocusRequester> eliminado", s.contains("mutableMapOf<String, FocusRequester>"))
        assertFalse("scrim escuro literal removido", Regex("Color\\(0x[0-9A-Fa-f]+\\)").containsMatchIn(s))
        assertFalse("zero 2o modal LanguageSelectorDialog empilhado", s.contains("LanguageSelectorDialog("))
        assertFalse("zero 2o modal WeatherCityDialog empilhado", s.contains("WeatherCityDialog("))
        assertFalse("zero 2o modal RemoteRemapDialog empilhado", s.contains("RemoteRemapDialog("))

        assertTrue("selecao rapida de 3 familias", s.contains("MenuThemeMode.GOOGLE_TV") && s.contains("MenuThemeMode.LIQUID_GLASS") && s.contains("MenuThemeMode.NOTHING_OS"))
        assertTrue("paleta Expressive condicional", s.contains("selectedMaterialVariant == MaterialVariant.EXPRESSIVE"))
        assertTrue("paleta Prisma condicional", s.contains("selectedLiquidGlassVariant == LiquidGlassVariant.OBSIDIAN_ORIGINAL"))
        assertTrue("paleta Glyph condicional", s.contains("selectedNothingVariant == NothingVariant.GLYPH"))
        assertTrue("iluminacao Auto/Dia/Noite", s.contains("GlassDayNightMode.entries"))
        assertTrue("favoritas rapidas com RGB_565", s.contains("preferRgb565 = preferRgb565"))
    }

    @Test
    fun `disclosure proeminente esta integrada diretamente no Passo 2 sem 2o dialog`() {
        val s = readSource("ui/components/OnboardingSetupDialog.kt")
        assertFalse("não abre 2o AccessibilityDisclosureDialog por cima", s.contains("AccessibilityDisclosureDialog("))
        assertTrue(s.contains("R.string.accessibility_disclosure_title"))
        assertTrue(s.contains("R.string.accessibility_disclosure_body"))
        assertTrue(s.contains("R.string.accessibility_disclosure_privacy_body"))
        assertTrue(s.contains("R.string.accessibility_disclosure_accept"))
        assertTrue(s.contains("R.string.accessibility_disclosure_decline"))
        assertTrue(s.contains("onAccessibilityDisclosureDeclined()"))
    }

    @Test
    fun `zero referencias playstore proibidas no assistente`() {
        val s = readSource("ui/components/OnboardingSetupDialog.kt")
        listOf("CleanYourTV", "Clean Debloat", "debloat", "LocalDnsVpn", "GitHubUpdater", "Pagar um café", "donation", "Donation").forEach { term ->
            assertFalse("assistente nao pode mencionar $term", s.contains(term, ignoreCase = true))
        }
        assertTrue("Saltar visivel desde o passo 1", s.contains("shouldShowSkipButton(step)") && s.contains("R.string.onboarding_skip"))
        assertTrue("BACK via policy", s.contains("OnboardingNavigationPolicy.resolveBackAction"))
    }
}
