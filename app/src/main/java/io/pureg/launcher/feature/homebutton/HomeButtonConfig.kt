package io.pureg.launcher.feature.homebutton

import androidx.compose.runtime.Immutable

/**
 * Estado atual do botão Home predefinido (resolução nativa em `debloat` ou Acessibilidade em `standard`).
 */
@Immutable
data class HomeButtonConfig(
    val isServiceEnabledInSystem: Boolean = false,
    val isInterceptEnabled: Boolean = true,
    val isResolvedAsDefaultHome: Boolean = false,
    val currentResolvedHomePackage: String? = null,
) {
    val isEffectivelyActive: Boolean
        get() = isResolvedAsDefaultHome || (isServiceEnabledInSystem && isInterceptEnabled)
}
