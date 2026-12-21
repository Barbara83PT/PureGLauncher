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
    fun `assistente de 4 passos usa esqueleto unico sem loop de 12 frames nem cores literais`() {
        val s = readSource("ui/components/OnboardingSetupDialog.kt")
        assertEquals(4, OnboardingNavigationPolicy.TOTAL_STEPS)
        assertFalse("hack repeat(12) eliminado", s.contains("repeat(12)"))
        assertTrue("aguarda 1 frame antes de requestFocus", s.contains("withFrameNanos { }"))
        assertFalse("mutableMapOf<String, FocusRequester> eliminado", s.contains("mutableMapOf<String, FocusRequester>"))
        assertFalse("scrim escuro literal removido", Regex("Color\\(0x[0-9A-Fa-f]+\\)").containsMatchIn(s))
        assertFalse("zero 2o modal LanguageSelectorDialog empilhado", s.contains("LanguageSelectorDialog("))
        assertFalse("zero 2o modal WeatherCityDialog empilhado", s.contains("WeatherCityDialog("))
        assertTrue("Passo 2 permite abrir RemoteRemapDialog opcional", s.contains("RemoteRemapDialog("))
        assertTrue("Passo 3 integra CitySearchAutocompleteSection", s.contains("CitySearchAutocompleteSection("))

        assertTrue("selecao direta dos 3 temas", s.contains("MenuThemeMode.GOOGLE_TV") && s.contains("MenuThemeMode.LIQUID_GLASS") && s.contains("MenuThemeMode.NOTHING_OS"))
        assertFalse("zero sub-variantes no Onboarding Passo 1", s.contains("MaterialVariant") || s.contains("LiquidGlassVariant") || s.contains("NothingVariant"))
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

    @Test
    fun `fundo de marca dedicado substitui a Home durante o onboarding`() {
        val onboardingSrc = readSource("ui/components/OnboardingSetupDialog.kt")
        assertTrue("usa fundo de marca Dia", onboardingSrc.contains("R.drawable.img_static_bg_brand_day"))
        assertTrue("usa fundo de marca Noite", onboardingSrc.contains("R.drawable.img_static_bg_brand_night"))
        assertTrue("usa ContentScale.Crop no fundo de marca", onboardingSrc.contains("ContentScale.Crop"))
        assertTrue("respeita preferRgb565 no fundo de marca", onboardingSrc.contains(".allowRgb565(perf.preferRgb565)"))
        assertTrue("impede foco D-Pad no fundo de marca", onboardingSrc.contains(".focusProperties { canFocus = false }"))

        val mainSrc = readSource("MainActivity.kt")
        assertTrue("define showOnboarding", mainSrc.contains("val showOnboarding = (!uiState.onboardingCompleted || forceShowOnboarding) && !showScreensaverOverlay"))
        assertTrue("oculta PureGLauncherShell durante onboarding", mainSrc.contains("if (showOnboarding) {\n                            OnboardingBrandBackdrop("))
    }
}
