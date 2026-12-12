package io.pureg.launcher.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingPhase3ContractTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun `passo 2 estaciona foco antes de cada troca e restaura por retry`() {
        val s = readSource("ui/components/OnboardingSetupDialog.kt")
        assertTrue(s.contains("val stableOnboardingFocusRequester = remember { FocusRequester() }"))
        assertTrue(s.contains(".focusRequester(stableOnboardingFocusRequester)"))
        assertTrue(s.contains(".focusTarget()"))
        val stableIdx = s.indexOf(".focusRequester(stableOnboardingFocusRequester)")
        val step2Idx = s.indexOf("// Passo 2:", stableIdx)
        assertTrue("estavel acima do corpo do Passo 2", stableIdx in 0 until step2Idx)
        assertTrue(s.contains("fun parkOnStableOnboarding()"))
        assertTrue(s.contains("withFrameNanos"))
        assertTrue(s.contains("repeat(12)"))
        assertTrue(s.contains("if (restored) pendingStep2FocusKey = null"))
        listOf(
            "onMenuThemeModeChange(MenuThemeMode.GOOGLE_TV)",
            "onMenuThemeModeChange(MenuThemeMode.LIQUID_GLASS)",
            "onMenuThemeModeChange(MenuThemeMode.NOTHING_OS)",
            "onMaterialVariantChange(MaterialVariant.TONAL)",
            "onLiquidGlassVariantChange(LiquidGlassVariant.OBSIDIAN_ORIGINAL)",
            "onNothingVariantChange(NothingVariant.GLYPH)",
            "onExpressiveAccentPaletteChange(palette)",
            "onPrismaAccentPaletteChange(palette)",
            "onGlyphAccentPaletteChange(palette)",
            "onGlassDayNightModeChange(mode)",
        ).forEach { call ->
            val callIdx = s.indexOf(call)
            val parkIdx = s.lastIndexOf("parkOnStableOnboarding()", callIdx)
            assertTrue("park antes de $call", parkIdx in 0 until callIdx && callIdx - parkIdx < 400)
        }
        assertTrue("paleta Expressive condicional", s.contains("selectedMaterialVariant == MaterialVariant.EXPRESSIVE"))
        assertTrue("paleta Prisma condicional", s.contains("selectedLiquidGlassVariant == LiquidGlassVariant.OBSIDIAN_ORIGINAL"))
        assertTrue("paleta Glyph condicional", s.contains("selectedNothingVariant == NothingVariant.GLYPH"))
        assertTrue("iluminacao Auto/Dia/Noite", s.contains("GlassDayNightMode.entries"))
    }

    @Test
    fun `disclosure interposta antes de qualquer Acessibilidade no assistente`() {
        val s = readSource("ui/components/OnboardingSetupDialog.kt")
        assertTrue(s.contains("showAccessibilityDisclosure = true"))
        assertTrue(s.contains("onOpenAccessibilitySettings = { showAccessibilityDisclosure = true }"))
        assertTrue(s.contains("AccessibilityDisclosureDialog("))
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
