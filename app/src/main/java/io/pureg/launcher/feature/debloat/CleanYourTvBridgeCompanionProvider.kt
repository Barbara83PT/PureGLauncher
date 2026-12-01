package io.pureg.launcher.feature.debloat

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.watchnext.WatchNextAdbResult
import kotlinx.coroutines.flow.StateFlow

/**
 * Implementação única compatível com a Google Play Store para a **PureG Launcher**.
 * Não embute motor ADB nem permissões privilegiadas; comunica exclusivamente por
 * ponte AIDL verificada por assinatura com o APK autónomo **CleanYourTV** quando instalado.
 */
class CleanYourTvBridgeCompanionProvider : DebloatFeatureProvider {

    private lateinit var client: CleanYourTvCompanionClient

    override val capability: DebloatCapability
        get() {
            val status = if (::client.isInitialized) {
                client.inspectQuickSync()
            } else {
                CleanYourTvBridgeStatus()
            }
            return DebloatCapability(
                isIncludedInBuild = false,
                editionName = BuildConfig.EDITION_NAME,
                isCompanionInstalled = status.isInstalled,
                isCompanionTrusted = status.isTrusted,
            )
        }

    override val bridgeStatus: StateFlow<CleanYourTvBridgeStatus>
        get() = client.statusFlow

    override fun initialize(context: Context) {
        client = CleanYourTvCompanionClient(context)
        client.inspectQuickSync()
    }

    override suspend fun refreshBridgeStatus(): CleanYourTvBridgeStatus {
        return client.refreshStatus()
    }

    override suspend fun tryGrantReadTvListingsViaAdb(): Boolean {
        if (!capability.isCompanionTrusted) return false
        return client.grantReadTvListings()
    }

    override suspend fun repairCompetingRecoveryHomeIfNeeded(): Boolean {
        if (!capability.isCompanionTrusted) return false
        return client.repairRecoveryHome()
    }

    override suspend fun queryWatchNextAdbFallback(includeAppChannels: Boolean): WatchNextAdbResult? {
        if (!capability.isCompanionTrusted) return null
        return client.queryWatchNext(includeAppChannels)
    }

    @Composable
    override fun SettingsSectionEntry(
        modifier: Modifier,
        firstItemFocusRequester: FocusRequester,
        backToLeftFocusRequester: FocusRequester,
        onOpenCleanYourTv: () -> Unit,
        onSystemPermissionUpdated: () -> Unit,
        onFirstItemPlaced: () -> Unit,
        themeModeName: String,
        languageTag: String,
        ultraLight: Boolean,
    ) {
        CleanYourTvSettingsSectionContent(
            client = client,
            firstItemFocusRequester = firstItemFocusRequester,
            backToLeftFocusRequester = backToLeftFocusRequester,
            themeModeName = themeModeName,
            languageTag = languageTag,
            ultraLight = ultraLight,
            onSystemPermissionUpdated = onSystemPermissionUpdated,
            onFirstItemPlaced = onFirstItemPlaced,
            modifier = modifier,
        )
    }

    @Composable
    override fun CleanYourTvOverlay(
        onDismiss: () -> Unit,
        onSystemPermissionUpdated: () -> Unit,
        themeModeName: String,
        languageTag: String,
        ultraLight: Boolean,
    ) {
        CleanYourTvCompanionDialog(
            client = client,
            themeModeName = themeModeName,
            languageTag = languageTag,
            ultraLight = ultraLight,
            onDismiss = onDismiss,
            onSystemPermissionUpdated = onSystemPermissionUpdated,
        )
    }

    @Composable
    override fun RestoreStockLauncherDialog(
        onDismiss: () -> Unit,
        onFallbackToSystemPicker: () -> Unit,
    ) {
        CompanionRestoreStockDialog(
            client = client,
            onDismiss = onDismiss,
            onFallbackToSystemPicker = onFallbackToSystemPicker,
        )
    }

    @Composable
    override fun HomeButtonSettingsDialog(
        config: HomeButtonConfig,
        onToggleIntercept: (Boolean) -> Unit,
        onSystemModulesChanged: () -> Unit,
        onOpenAccessibilitySettings: () -> Unit,
        onOpenAppDetailsSettings: () -> Unit,
        onOpenCleanYourTv: () -> Unit,
        onDismiss: () -> Unit,
    ) {
        CompanionHomeButtonDialog(
            client = client,
            config = config,
            onToggleIntercept = onToggleIntercept,
            onSystemModulesChanged = onSystemModulesChanged,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenAppDetailsSettings = onOpenAppDetailsSettings,
            onOpenCleanYourTv = onOpenCleanYourTv,
            onDismiss = onDismiss,
        )
    }
}
