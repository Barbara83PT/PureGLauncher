package io.pureg.launcher.feature.debloat

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.watchnext.WatchNextAdbResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Implementação única compatível com a Google Play Store para a **PureG Launcher**.
 * Não embute motor ADB nem permissões privilegiadas; comunica exclusivamente por
 * ponte AIDL verificada por assinatura com o APK autónomo **CleanYourTV** quando instalado.
 */
class CleanYourTvBridgeCompanionProvider : DebloatFeatureProvider {

    private var appContext: Context? = null
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client: CleanYourTvCompanionClient by lazy {
        val context = requireNotNull(appContext) {
            "initialize(context) tem de ser chamado antes de usar a ponte CleanYourTV"
        }
        CleanYourTvCompanionClient(context)
    }

    private val installerGateway: CompanionAppInstallerGateway by lazy {
        val context = requireNotNull(appContext) {
            "initialize(context) tem de ser chamado antes de usar o instalador CleanYourTV"
        }
        GitHubCompanionAppInstaller(appContext = context)
    }

    override val capability: DebloatCapability
        get() {
            val cached = cachedCapability
            if (cached != null && cachedEdition == BuildConfig.EDITION_NAME) return cached

            val status = if (appContext != null) {
                runCatching { client.statusFlow.value }.getOrNull() ?: CleanYourTvBridgeStatus()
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

    /**
     * O getter de [capability] consultava o PackageManager (queryIntentServices, getPackageInfo
     * e hash de certificados) em cada leitura — e era lido dentro do `combine` que constrói o
     * estado da UI. O resultado passa a ser memoizado e invalidado quando um pacote muda.
     */
    @Volatile
    private var cachedCapability: DebloatCapability? = null

    @Volatile
    private var cachedEdition: String? = null

    private fun invalidateCapabilityCache() {
        cachedCapability = null
        cachedEdition = null
    }

    val bridgeStatus: StateFlow<CleanYourTvBridgeStatus>
        get() {
            if (appContext == null) {
                return MutableStateFlow(CleanYourTvBridgeStatus()).asStateFlow()
            }
            return runCatching { client.statusFlow }.getOrElse {
                MutableStateFlow(CleanYourTvBridgeStatus()).asStateFlow()
            }
        }

    override fun initialize(context: Context) {
        appContext = context.applicationContext
        ioScope.launch {
            val status = runCatching { client.inspectQuickSync() }.getOrNull() ?: return@launch
            updateCapabilityCache(status)
        }
    }

    override suspend fun refreshBridgeStatus() {
        val status = client.refreshStatus()
        updateCapabilityCache(status)
    }

    private fun updateCapabilityCache(status: CleanYourTvBridgeStatus) {
        cachedCapability = DebloatCapability(
            isIncludedInBuild = false,
            editionName = BuildConfig.EDITION_NAME,
            isCompanionInstalled = status.isInstalled,
            isCompanionTrusted = status.isTrusted,
        )
        cachedEdition = BuildConfig.EDITION_NAME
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

    override suspend fun syncAppearanceToCompanion(
        themeProfileName: String,
        dayNightModeName: String,
    ): Boolean {
        if (!capability.isCompanionTrusted) return false
        return client.syncAppearance(themeProfileName, dayNightModeName)
    }

    override suspend fun tryGrantRestrictedSettingsViaAdb(): Boolean {
        if (!capability.isCompanionTrusted) return false
        return client.grantRestrictedSettings()
    }

    @Composable
    override fun SettingsSectionEntry(
        modifier: Modifier,
        firstItemFocusRequester: FocusRequester,
        backToLeftFocusRequester: FocusRequester,
        onOpenCompanion: () -> Unit,
        onSystemPermissionUpdated: () -> Unit,
        onFirstItemPlaced: () -> Unit,
        themeModeName: String,
        languageTag: String,
        ultraLight: Boolean,
    ) {
        CleanYourTvSettingsSectionContent(
            client = client,
            installerGateway = installerGateway,
            firstItemFocusRequester = firstItemFocusRequester,
            backToLeftFocusRequester = backToLeftFocusRequester,
            themeModeName = themeModeName,
            languageTag = languageTag,
            ultraLight = ultraLight,
            onSystemPermissionUpdated = {
                ioScope.launch {
                    runCatching { refreshBridgeStatus() }
                }
                onSystemPermissionUpdated()
            },
            onFirstItemPlaced = onFirstItemPlaced,
            modifier = modifier,
        )
    }

    @Composable
    override fun CompanionOverlay(
        onDismiss: () -> Unit,
        onSystemPermissionUpdated: () -> Unit,
        themeModeName: String,
        languageTag: String,
        ultraLight: Boolean,
    ) {
        CleanYourTvCompanionDialog(
            client = client,
            installerGateway = installerGateway,
            themeModeName = themeModeName,
            languageTag = languageTag,
            ultraLight = ultraLight,
            onDismiss = onDismiss,
            onSystemPermissionUpdated = {
                ioScope.launch {
                    runCatching { refreshBridgeStatus() }
                }
                onSystemPermissionUpdated()
            },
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
        onOpenCompanion: () -> Unit,
        onDismiss: () -> Unit,
        onDontShowAgain: (() -> Unit)?,
        onAccessibilityDisclosureDeclined: () -> Unit,
    ) {
        CompanionHomeButtonDialog(
            client = client,
            config = config,
            onToggleIntercept = onToggleIntercept,
            onSystemModulesChanged = onSystemModulesChanged,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenAppDetailsSettings = onOpenAppDetailsSettings,
            onOpenCleanYourTv = onOpenCompanion,
            onDismiss = onDismiss,
            onDontShowAgain = onDontShowAgain,
            onAccessibilityDisclosureDeclined = onAccessibilityDisclosureDeclined,
        )
    }
}

fun createFlavorDebloatFeatureProvider(application: Application): DebloatFeatureProvider =
    CleanYourTvBridgeCompanionProvider().apply {
        initialize(application)
    }
