package io.pureg.launcher.feature.debloat

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.watchnext.WatchNextAdbResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Implementação única compatível com a Google Play Store para a **PureG Launcher**.
 * Não embute motor ADB nem permissões privilegiadas; comunica exclusivamente por
 * ponte AIDL verificada por assinatura com o APK autónomo **CleanYourTV** quando instalado.
 */
class CleanYourTvBridgeCompanionProvider : DebloatFeatureProvider {

    private var appContext: Context? = null

    /**
     * Auditoria A2: a criação do client + [CleanYourTvCompanionClient.inspectQuickSync]
     * (PackageManager.getPackageInfo) deixou de correr no onCreate da Application —
     * passa a ser lazy no primeiro uso real, fora do caminho do 1.º frame.
     */
    private val client: CleanYourTvCompanionClient by lazy {
        val context = requireNotNull(appContext) {
            "initialize(context) tem de ser chamado antes de usar a ponte CleanYourTV"
        }
        CleanYourTvCompanionClient(context).also { it.inspectQuickSync() }
    }

    override val capability: DebloatCapability
        get() {
            val cached = cachedCapability
            if (cached != null && cachedEdition == BuildConfig.EDITION_NAME) return cached

            val status = if (appContext != null) {
                runCatching { client.inspectQuickSync() }.getOrNull() ?: CleanYourTvBridgeStatus()
            } else {
                CleanYourTvBridgeStatus()
            }
            val computed = DebloatCapability(
                isIncludedInBuild = false,
                editionName = BuildConfig.EDITION_NAME,
                isCompanionInstalled = status.isInstalled,
                isCompanionTrusted = status.isTrusted,
            )
            cachedCapability = computed
            cachedEdition = BuildConfig.EDITION_NAME
            return computed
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
    }

    override suspend fun refreshBridgeStatus() {
        client.refreshStatus()
        invalidateCapabilityCache()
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
        onOpenCompanion: () -> Unit,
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
    override fun CompanionOverlay(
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
