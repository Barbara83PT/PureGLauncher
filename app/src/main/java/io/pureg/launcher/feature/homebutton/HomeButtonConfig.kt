package io.pureg.launcher.feature.homebutton

import androidx.compose.runtime.Immutable

/**
 * Estado real do [PureGHomeAccessibilityService] no sistema.
 *
 * A distinção é essencial no Android TV 14: após uma atualização do APK
 * (`PACKAGE_REPLACED`) o serviço continua **listado** em
 * `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` mas o processo anterior é morto
 * (`ActivityManager: Force stopping io.pureg.launcher ... installPackageLI`) e o Android
 * não volta a ligá-lo sozinho — o serviço fica *zombie*. A UI tem de explicar que basta
 * desligar e voltar a ligar em Definições de Acessibilidade.
 */
enum class AccessibilityServiceState {
    /** Não está em `ENABLED_ACCESSIBILITY_SERVICES` (ou o master switch está desligado). */
    DISABLED,

    /**
     * Listado nas Definições de Acessibilidade mas **sem instância ativa em memória** —
     * estado zombie típico após atualização do APK ou após o sistema bloquear a ligação
     * por `ACCESS_RESTRICTED_SETTINGS: deny`.
     */
    LISTED_ZOMBIE,

    /** Ligado e com `onServiceConnected` já executado. */
    RUNNING,
}

/**
 * Estado atual do botão Home predefinido (resolução nativa em `debloat` ou Acessibilidade em `standard`).
 */
@Immutable
data class HomeButtonConfig(
    val isServiceEnabledInSystem: Boolean = false,
    val isInterceptEnabled: Boolean = true,
    val isResolvedAsDefaultHome: Boolean = false,
    val currentResolvedHomePackage: String? = null,
    /** Classificação detalhada usada pela UI para explicar o estado real. */
    val accessibilityState: AccessibilityServiceState = AccessibilityServiceState.DISABLED,
    /**
     * Verdadeiro quando o sistema bloqueia a ativação por política de definições restritas
     * (Android 13/14 com APK sideloaded): `ACCESS_RESTRICTED_SETTINGS: deny` no appops.
     */
    val isRestrictedSettingsBlocked: Boolean = false,
) {
    /** Activo apenas quando o serviço corre (nunca em zombie) ou em modo debloat nativo. */
    val isEffectivelyActive: Boolean
        get() = isResolvedAsDefaultHome ||
            (isServiceOperational && isInterceptEnabled)

    /** Operacional só quando o serviço corre de facto (zombie nunca conta). */
    val isServiceOperational: Boolean
        get() = accessibilityState == AccessibilityServiceState.RUNNING

    val isZombie: Boolean
        get() = accessibilityState == AccessibilityServiceState.LISTED_ZOMBIE
}

/**
 * Resolve o estado do serviço de acessibilidade a partir das três fontes do sistema.
 * Função pura para poder ser testada na JVM sem Android.
 *
 * @param listedInSettings `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` contém o serviço
 *   (já normalizado por [HomeButtonServiceParser]).
 * @param masterEnabled `Settings.Secure.ACCESSIBILITY_ENABLED == 1`.
 * @param runtimeConnected `PureGHomeAccessibilityService.isConnected` (instância em memória).
 * @param resolvedHomeIsPureG Verdadeiro quando a launcher é o Home predefinido (debloat nativo).
 */
fun resolveAccessibilityServiceState(
    listedInSettings: Boolean,
    masterEnabled: Boolean,
    runtimeConnected: Boolean,
    resolvedHomeIsPureG: Boolean = false,
): AccessibilityServiceState = when {
    runtimeConnected -> AccessibilityServiceState.RUNNING
    // Em modo debloat nativo o serviço de acessibilidade não é necessário.
    resolvedHomeIsPureG -> AccessibilityServiceState.RUNNING
    listedInSettings && masterEnabled -> AccessibilityServiceState.LISTED_ZOMBIE
    else -> AccessibilityServiceState.DISABLED
}
