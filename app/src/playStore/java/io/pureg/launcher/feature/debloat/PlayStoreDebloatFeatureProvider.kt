package io.pureg.launcher.feature.debloat

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.ui.components.HomeButtonConfigDialog

/**
 * Implementação 100% isolada para o flavor **Google Play Store**:
 * não consulta pacotes externos nem apresenta links de transferência de APKs fora da loja,
 * mantendo a configuração oficial do botão Home via Acessibilidade do Android TV e o seletor
 * de Launcher do sistema.
 */
class PlayStoreDebloatFeatureProvider : DebloatFeatureProvider {

    override val capability: DebloatCapability = DebloatCapability(
        isIncludedInBuild = false,
        editionName = BuildConfig.EDITION_NAME,
        isCompanionInstalled = false,
        isCompanionTrusted = false,
    )

    override fun initialize(context: Context) = Unit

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
    ) = Unit

    @Composable
    override fun CompanionOverlay(
        onDismiss: () -> Unit,
        onSystemPermissionUpdated: () -> Unit,
        themeModeName: String,
        languageTag: String,
        ultraLight: Boolean,
    ) = Unit

    @Composable
    override fun RestoreStockLauncherDialog(
        onDismiss: () -> Unit,
        onFallbackToSystemPicker: () -> Unit,
    ) {
        LaunchedEffect(Unit) {
            onFallbackToSystemPicker()
            onDismiss()
        }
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
        HomeButtonConfigDialog(
            config = config,
            onToggleIntercept = onToggleIntercept,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenAppDetailsSettings = onOpenAppDetailsSettings,
            onDismiss = onDismiss,
            onDontShowAgain = onDontShowAgain,
            onAccessibilityDisclosureDeclined = onAccessibilityDisclosureDeclined,
        )
    }
}

fun createFlavorDebloatFeatureProvider(
    @Suppress("UNUSED_PARAMETER") application: Application,
): DebloatFeatureProvider = PlayStoreDebloatFeatureProvider()
