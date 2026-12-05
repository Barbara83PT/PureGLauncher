package io.pureg.launcher.feature.debloat

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.watchnext.WatchNextAdbResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Descreve o estado do complemento **CleanYourTV** em relação à **PureG Launcher**.
 * A launcher mantém o núcleo 100% compatível com a Play Store e comunica com a aplicação
 * companheira autónoma `io.pureg.cleanyourtv` através de uma ponte AIDL autenticada por assinatura.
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
 * Contrato entre o núcleo da launcher e o complemento autónomo **CleanYourTV**.
 */
interface DebloatFeatureProvider {
    val capability: DebloatCapability

    val bridgeStatus: StateFlow<CleanYourTvBridgeStatus>
        get() = MutableStateFlow(CleanYourTvBridgeStatus()).asStateFlow()

    fun initialize(context: Context)

    suspend fun refreshBridgeStatus(): CleanYourTvBridgeStatus = CleanYourTvBridgeStatus()

    suspend fun tryGrantReadTvListingsViaAdb(): Boolean = false

    suspend fun repairCompetingRecoveryHomeIfNeeded(): Boolean = false

    suspend fun queryWatchNextAdbFallback(includeAppChannels: Boolean = true): WatchNextAdbResult? = null

    @Composable
    fun SettingsSectionEntry(
        modifier: Modifier,
        firstItemFocusRequester: FocusRequester,
        backToLeftFocusRequester: FocusRequester,
        onOpenCleanYourTv: () -> Unit,
        onSystemPermissionUpdated: () -> Unit,
        onFirstItemPlaced: () -> Unit,
        themeModeName: String,
        languageTag: String,
        ultraLight: Boolean,
    )

    @Composable
    fun CleanYourTvOverlay(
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
        onOpenCleanYourTv: () -> Unit,
        onDismiss: () -> Unit,
        onDontShowAgain: (() -> Unit)? = null,
    )
}
