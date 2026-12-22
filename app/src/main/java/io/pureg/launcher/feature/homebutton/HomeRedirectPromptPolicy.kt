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

    /**
     * Janela mínima de indisponibilidade contínua (com a Activity em `RESUMED`)
     * antes de considerar que o serviço de Acessibilidade caiu realmente —
     * evita falsos pop-ups perante rebinds rápidos do Android 14 ou `UiAutomation`.
     */
    const val RECOVERY_GRACE_PERIOD_MS = 4_000L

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

    /**
     * Avalia se uma perda de ligação em sessão deve disparar a reavaliação do diálogo
     * de recuperação: exige que a Activity esteja em `RESUMED`, que o serviço continue
     * desligado (`!serviceEnabledNow`) e que tenham decorrido pelo menos [gracePeriodMs]
     * contínuos desde a deteção da queda.
     */
    fun shouldReevaluateAfterDrop(
        serviceEnabledNow: Boolean,
        isActivityResumed: Boolean,
        dropStartedElapsedMs: Long?,
        nowElapsedMs: Long,
        gracePeriodMs: Long = RECOVERY_GRACE_PERIOD_MS,
    ): Boolean {
        if (serviceEnabledNow || !isActivityResumed || dropStartedElapsedMs == null) return false
        return (nowElapsedMs - dropStartedElapsedMs) >= gracePeriodMs
    }
}
