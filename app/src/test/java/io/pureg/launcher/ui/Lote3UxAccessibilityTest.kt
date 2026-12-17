package io.pureg.launcher.ui

import io.pureg.launcher.R
import io.pureg.launcher.feature.dns.PrivateDnsLabels
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.ui.components.DpadRtlFocusResolver
import io.pureg.launcher.ui.components.OnboardingNavigationPolicy
import io.pureg.launcher.ui.screens.AppsScreenBackPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Testes unitários do Lote 3: UX, ergonomia D-Pad (Onboarding BACK/Saltar, Apps Ocultas BACK,
 * fim de linha das Definições + acesso a SettingsVersionRow), modo DNS localizado,
 * legibilidade 10-foot (>= 12sp) e acessibilidade TalkBack / ponteiro.
 */
class Lote3UxAccessibilityTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `onboarding BACK sai no passo 0, recua nos passos 2 a 5 e Saltar esta disponivel desde o passo 1`() {
        assertEquals(
            OnboardingNavigationPolicy.BackOutcome.DismissIntro,
            OnboardingNavigationPolicy.resolveBackAction(currentStep = 0, isMicroIntroVisible = true),
        )
        assertEquals(
            OnboardingNavigationPolicy.BackOutcome.ExitOnboarding,
            OnboardingNavigationPolicy.resolveBackAction(currentStep = 0, isMicroIntroVisible = false),
        )
        for (step in 1..4) {
            assertEquals(
                OnboardingNavigationPolicy.BackOutcome.GoToStep(step - 1),
                OnboardingNavigationPolicy.resolveBackAction(currentStep = step, isMicroIntroVisible = false),
            )
        }
        for (step in 0..4) {
            assertTrue(
                "Botão Saltar deve estar disponível desde o passo 1 (step=$step)",
                OnboardingNavigationPolicy.shouldShowSkipButton(step),
            )
        }
    }

    @Test
    fun `BACK em Aplicacoes Ocultas fecha a vista de Ocultas antes de sair do ecra`() {
        assertTrue(AppsScreenBackPolicy.shouldCloseHiddenAppsOnBack(showHiddenApps = true, hasOpenedFolder = false))
        assertFalse(AppsScreenBackPolicy.shouldCloseHiddenAppsOnBack(showHiddenApps = false, hasOpenedFolder = false))
        assertFalse(AppsScreenBackPolicy.shouldCloseHiddenAppsOnBack(showHiddenApps = true, hasOpenedFolder = true))
    }

    @Test
    fun `modo DNS usa rotulos localizados em vez do nome cru do enum`() {
        assertEquals(R.string.dns_preset_automatic, PrivateDnsLabels.modeLabelRes(PrivateDnsMode.OFF))
        assertEquals(R.string.dns_preset_adguard, PrivateDnsLabels.modeLabelRes(PrivateDnsMode.ADGUARD_DEFAULT))
        assertEquals(R.string.dns_preset_cloudflare, PrivateDnsLabels.modeLabelRes(PrivateDnsMode.CLOUDFLARE))
        assertEquals(R.string.dns_preset_google, PrivateDnsLabels.modeLabelRes(PrivateDnsMode.GOOGLE))
        assertEquals(R.string.dns_preset_quad9, PrivateDnsLabels.modeLabelRes(PrivateDnsMode.QUAD9))
        assertEquals(R.string.dns_preset_custom, PrivateDnsLabels.modeLabelRes(PrivateDnsMode.CUSTOM))

        val settings = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        assertFalse("SettingsScreen não pode expor enum cru dnsState.configuredMode.name", settings.contains("dnsState.configuredMode.name"))
        // Resumo localizado via dnsSubtitle (sem nome cru do enum) em vez de modeLabelRes no cabeçalho.
        assertTrue(settings.contains("R.string.dns_status_disabled"))
        assertTrue(settings.contains("dnsSubtitle"))
    }

    @Test
    fun `barra de categorias das Definicoes tranca fim de linha em LTR e RTL e integra Sobre`() {
        val ltrLast = DpadRtlFocusResolver.resolveHorizontal(isRtl = false, start = null, end = "CANCEL")
        assertEquals("CANCEL", ltrLast.right)
        val rtlLast = DpadRtlFocusResolver.resolveHorizontal(isRtl = true, start = null, end = "CANCEL")
        assertEquals("CANCEL", rtlLast.left)

        val settings = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        val general = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/GeneralSystemSettingsPane.kt").readText()
        val advanced = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/AdvancedAboutSettingsPane.kt").readText()

        assertTrue(settings.contains("start = FocusRequester.Cancel"))
        assertTrue(settings.contains("down = nextCatRequester ?: FocusRequester.Cancel"))
        assertTrue(settings.contains("PrivacyPolicyDialog("))
        assertTrue(advanced.contains("R.string.privacy_policy_title"))
        assertTrue(general.contains("R.string.settings_language_title"))
    }

    @Test
    fun `switches expoem Role Switch e chips suportam clickable e tipografia respeita 12sp`() {
        val pureGCards = appFile("src/main/java/io/pureg/launcher/ui/components/PureGCards.kt").readText()
        val settingsComponents = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsComponents.kt").readText()
        val typeKt = appFile("src/main/java/io/pureg/launcher/ui/theme/Type.kt").readText()

        assertTrue(pureGCards.contains("role = Role.Switch"))
        assertTrue(pureGCards.contains("toggleableState = ToggleableState(checked)"))
        assertTrue(pureGCards.contains(".clickable("))
        assertTrue(settingsComponents.contains("role = Role.Switch"))
        assertTrue(settingsComponents.contains("toggleableState = ToggleableState(service.isEnabled)"))
        assertFalse("Type.kt não pode ter fontes abaixo de 12.sp", typeKt.contains("fontSize = 11.sp"))
    }
}
