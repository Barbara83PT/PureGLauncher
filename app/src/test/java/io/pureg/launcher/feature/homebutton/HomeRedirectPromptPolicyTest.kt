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
}
