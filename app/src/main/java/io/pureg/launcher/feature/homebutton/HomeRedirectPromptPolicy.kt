package io.pureg.launcher.feature.homebutton

/**
 * Auditoria M4: política pura (testável em JVM) que decide se o modal
 * "Redirecionamento do botão Home" deve aparecer num arranque frio.
 *
 * Regras:
 * - Se o serviço de Acessibilidade estiver ativo no sistema, o modal nunca aparece.
 * - Durante o onboarding (ou quando o onboarding é forçado), o modal não interfere.
 * - Só aparece quando o serviço já esteve ligado antes (recuperação) e há algo a
 *   recuperar (redirecionamento ativo sem ser home predefinida, ou mapeamentos remotos).
 * - Se o utilizador escolheu "Não voltar a mostrar", o modal deixa de bloquear os
 *   arranques frios (o acesso manual continua nas Definições).
 */
object HomeRedirectPromptPolicy {

    fun shouldShowOnLaunch(
        serviceEnabledInSystem: Boolean,
        onboardingCompleted: Boolean,
        previouslyConnected: Boolean,
        needsRecovery: Boolean,
        promptDismissed: Boolean,
        disclosureDeclined: Boolean = false,
    ): Boolean {
        if (serviceEnabledInSystem) return false
        if (!onboardingCompleted) return false
        if (promptDismissed || disclosureDeclined) return false
        return previouslyConnected && needsRecovery
    }
}
