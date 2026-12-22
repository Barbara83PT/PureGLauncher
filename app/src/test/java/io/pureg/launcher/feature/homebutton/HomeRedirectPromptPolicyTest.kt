package io.pureg.launcher.feature.homebutton

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Auditoria M4: o modal "Redirecionamento do botão Home" deixa de bloquear arranques
 * frios quando o utilizador escolhe "Não voltar a mostrar".
 */
class HomeRedirectPromptPolicyTest {

    @Test
    fun `serviço ativo nunca mostra o modal`() {
        assertFalse(
            HomeRedirectPromptPolicy.shouldShowOnLaunch(
                serviceEnabledInSystem = true,
                onboardingCompleted = true,
                previouslyConnected = true,
                needsRecovery = true,
                promptDismissed = false,
            ),
        )
    }

    @Test
    fun `onboarding incompleto nunca mostra o modal`() {
        assertFalse(
            HomeRedirectPromptPolicy.shouldShowOnLaunch(
                serviceEnabledInSystem = false,
                onboardingCompleted = false,
                previouslyConnected = true,
                needsRecovery = true,
                promptDismissed = false,
            ),
        )
    }

    @Test
    fun `dismiss persistido deixa de mostrar em arranques frios`() {
        // Cenário exato da auditoria: serviço inativo + redirecionamento ativo +
        // não é home predefinida => antes mostrava em TODOS os arranques frios.
        assertTrue(
            HomeRedirectPromptPolicy.shouldShowOnLaunch(
                serviceEnabledInSystem = false,
                onboardingCompleted = true,
                previouslyConnected = true,
                needsRecovery = true,
                promptDismissed = false,
            ),
        )

        assertFalse(
            HomeRedirectPromptPolicy.shouldShowOnLaunch(
                serviceEnabledInSystem = false,
                onboardingCompleted = true,
                previouslyConnected = true,
                needsRecovery = true,
                promptDismissed = true,
            ),
        )
    }

    @Test
    fun `sem ligação anterior do serviço não mostra`() {
        assertFalse(
            HomeRedirectPromptPolicy.shouldShowOnLaunch(
                serviceEnabledInSystem = false,
                onboardingCompleted = true,
                previouslyConnected = false,
                needsRecovery = true,
                promptDismissed = false,
            ),
        )
    }

    @Test
    fun `sem necessidade de recuperação não mostra`() {
        assertFalse(
            HomeRedirectPromptPolicy.shouldShowOnLaunch(
                serviceEnabledInSystem = false,
                onboardingCompleted = true,
                previouslyConnected = true,
                needsRecovery = false,
                promptDismissed = false,
            ),
        )
    }

    @Test
    fun `recuperação necessária e sem dismiss mostra`() {
        assertTrue(
            HomeRedirectPromptPolicy.shouldShowOnLaunch(
                serviceEnabledInSystem = false,
                onboardingCompleted = true,
                previouslyConnected = true,
                needsRecovery = true,
                promptDismissed = false,
                disclosureDeclined = false,
            ),
        )
    }

    @Test
    fun `recusa da divulgacao proeminente impede bloqueio em arranques frios`() {
        assertFalse(
            HomeRedirectPromptPolicy.shouldShowOnLaunch(
                serviceEnabledInSystem = false,
                onboardingCompleted = true,
                previouslyConnected = true,
                needsRecovery = true,
                promptDismissed = false,
                disclosureDeclined = true,
            ),
        )
    }

    @Test
    fun `queda transitoria inferior a 4 segundos nao dispara dialogo de recuperacao`() {
        assertFalse(
            HomeRedirectPromptPolicy.shouldReevaluateAfterDrop(
                serviceEnabledNow = false,
                isActivityResumed = true,
                dropStartedElapsedMs = 10_000L,
                nowElapsedMs = 13_999L,
            ),
        )
    }

    @Test
    fun `queda sustentada igual ou superior a 4 segundos em RESUMED permite reavaliar`() {
        assertTrue(
            HomeRedirectPromptPolicy.shouldReevaluateAfterDrop(
                serviceEnabledNow = false,
                isActivityResumed = true,
                dropStartedElapsedMs = 10_000L,
                nowElapsedMs = 10_000L + HomeRedirectPromptPolicy.RECOVERY_GRACE_PERIOD_MS,
            ),
        )
    }

    @Test
    fun `servico religado ou activity fora de RESUMED nunca dispara recuperacao`() {
        assertFalse(
            HomeRedirectPromptPolicy.shouldReevaluateAfterDrop(
                serviceEnabledNow = true,
                isActivityResumed = true,
                dropStartedElapsedMs = 10_000L,
                nowElapsedMs = 20_000L,
            ),
        )
        assertFalse(
            HomeRedirectPromptPolicy.shouldReevaluateAfterDrop(
                serviceEnabledNow = false,
                isActivityResumed = false,
                dropStartedElapsedMs = 10_000L,
                nowElapsedMs = 20_000L,
            ),
        )
        assertFalse(
            HomeRedirectPromptPolicy.shouldReevaluateAfterDrop(
                serviceEnabledNow = false,
                isActivityResumed = true,
                dropStartedElapsedMs = null,
                nowElapsedMs = 20_000L,
            ),
        )
    }
}
