package io.pureg.launcher.feature.debloat

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.watchnext.WatchNextAdbResult

/**
 * Descreve o estado do módulo opcional de gestão de sistema por flavor.
 * Porta de extensão para a ponte opcional PureG Clean Debloat na edição GitHub.
 */
@Immutable
data class DebloatCapability(
    val isIncludedInBuild: Boolean,
    val editionName: String,
    val isCompanionInstalled: Boolean = false,
    val isCompanionTrusted: Boolean = false,
) {
    val isCompanionReady: Boolean
        get() = isIncludedInBuild || isCompanionTrusted
}

/**
 * Contrato neutro entre o núcleo da launcher e a implementação específica de cada flavor.
 */
interface DebloatFeatureProvider {
    val capability: DebloatCapability

    fun initialize(context: Context)

    suspend fun refreshBridgeStatus() = Unit

    suspend fun tryGrantReadTvListingsViaAdb(): Boolean = false

    suspend fun repairCompetingRecoveryHomeIfNeeded(): Boolean = false

    suspend fun queryWatchNextAdbFallback(includeAppChannels: Boolean = true): WatchNextAdbResult? = null

    suspend fun syncAppearanceToCompanion(
        themeProfileName: String,
        dayNightModeName: String,
    ): Boolean = false

    suspend fun tryGrantRestrictedSettingsViaAdb(): Boolean = false

    @Composable
    fun SettingsSectionEntry(
        modifier: Modifier,
        firstItemFocusRequester: FocusRequester,
        backToLeftFocusRequester: FocusRequester,
        onOpenCompanion: () -> Unit,
        onSystemPermissionUpdated: () -> Unit,
        onFirstItemPlaced: () -> Unit,
        themeModeName: String,
        languageTag: String,
        ultraLight: Boolean,
    )

    @Composable
    fun CompanionOverlay(
        onDismiss: () -> Unit,
        onSystemPermissionUpdated: () -> Unit,
        themeModeName: String,
        languageTag: String,
        ultraLight: Boolean,
    )

    @Composable
    fun RestoreStockLauncherDialog(
        onDismiss: () -> Unit,
        onFallbackToSystemPicker: () -> Unit,
    )

    @Composable
    fun HomeButtonSettingsDialog(
        config: HomeButtonConfig,
        onToggleIntercept: (Boolean) -> Unit,
        onSystemModulesChanged: () -> Unit,
        onOpenAccessibilitySettings: () -> Unit,
        onOpenAppDetailsSettings: () -> Unit,
        onOpenCompanion: () -> Unit,
        onDismiss: () -> Unit,
        onDontShowAgain: (() -> Unit)?,
        onAccessibilityDisclosureDeclined: () -> Unit,
    )
}
