package io.pureg.launcher.ui.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.feature.updater.UpdaterGateway
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGSectionCard
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.SettingsInfoCard
import io.pureg.launcher.ui.screens.SettingsToggleCard
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGColors

/**
 * Modal temático «Sobre · Privacidade · Atualizações» (Stitch `sobre_privacidade_atualiza_es_*`).
 * Herda tema/modo ativos via [PureGGlassDialogSurface] + scheme atual. BACK fecha o
 * Dialog do sistema e devolve foco ao botão de rodapé que o abriu (via `onDismiss`).
 * No flavor Play Store os blocos GitHub (atualizações + QR) nem são compostos.
 */
@Composable
fun AboutSettingsModal(
    editionLabel: String,
    updaterGateway: UpdaterGateway?,
    autoCheckUpdatesOnStartup: Boolean,
    onAutoCheckUpdatesOnStartupToggle: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val scheme = LocalPureGVisualScheme.current
    var showUpdaterDialog by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    val firstFocusRequester = remember { FocusRequester() }
    val updaterNotice = updaterGateway?.uiNotice?.collectAsStateWithLifecycle()?.value
    val updateAvailable = updaterNotice?.isUpdateAvailable == true
    val updateChecking = updaterNotice?.isChecking == true
    val showGithubBlocks = BuildConfig.ENABLE_GITHUB_UPDATER

    LaunchedEffect(Unit) {
        runCatching { firstFocusRequester.requestFocus() }
    }
    LaunchedEffect(showUpdaterDialog, showPrivacy) {
        if (!showUpdaterDialog && !showPrivacy) {
            runCatching { firstFocusRequester.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = {
            onDismiss()
            runCatching { onClosedFocusRequester?.requestFocus() }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.padding(horizontal = 48.dp, vertical = 28.dp)) {
            PureGGlassDialogSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = scheme.primary,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_about_modal_title),
                                style = androidx.tv.material3.MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = scheme.displayFont,
                                ),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_about_modal_close_hint),
                                style = androidx.tv.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        PureGFilterChip(
                            label = stringResource(R.string.app_menu_close),
                            selected = false,
                            onClick = {
                                onDismiss()
                                runCatching { onClosedFocusRequester?.requestFocus() }
                            },
                            modifier = Modifier.focusRequester(firstFocusRequester),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(scheme.sheetBorder, RoundedCornerShape(999.dp))
                            .padding(vertical = 0.5.dp),
                    )

                    if (showGithubBlocks) {
                        SettingsInfoCard(
                            title = editionLabel,
                            description = stringResource(
                                R.string.updater_current_version_format,
                                stringResource(R.string.app_version_format, BuildConfig.VERSION_NAME),
                            ),
                            iconVector = Icons.Rounded.Info,
                        )
                        SettingsActionCard(
                            title = stringResource(R.string.settings_updater_title),
                            subtitle = stringResource(R.string.settings_updater_desc),
                            iconVector = Icons.Rounded.Refresh,
                            accentColor = if (updateAvailable) PureGColors.Secondary else PureGColors.Primary,
                            trailingBadge = when {
                                updateChecking -> stringResource(R.string.settings_update_checking)
                                updateAvailable -> stringResource(R.string.settings_update_action)
                                else -> stringResource(R.string.app_version_format, BuildConfig.VERSION_NAME)
                            },
                            onClick = { showUpdaterDialog = true },
                        )
                        SettingsToggleCard(
                            title = stringResource(R.string.settings_auto_update_check_title),
                            subtitle = stringResource(R.string.settings_auto_update_check_desc),
                            checked = autoCheckUpdatesOnStartup,
                            onCheckedChange = onAutoCheckUpdatesOnStartupToggle,
                            iconRes = R.drawable.ic_refresh,
                        )
                    }

                    PureGSectionCard(
                        title = stringResource(R.string.app_name),
                        description = stringResource(R.string.about_brand_tagline),
                        iconRes = R.drawable.ic_tv,
                        accentColor = PureGColors.Primary,
                        descriptionMaxLines = 2,
                    )

                    // Identidade/creditos/privacidade reutilizam o painel existente;
                    // no Play Store o cartao QR nem chega a entrar (AboutSettingsPane filtra por flavor).
                    AboutSettingsPane(
                        editionLabel = editionLabel,
                        firstItemFocusRequester = remember { FocusRequester() },
                        backToLeftFocusRequester = firstFocusRequester,
                    )
                }
            }
        }
    }

    if (showUpdaterDialog && updaterGateway?.isSupported == true) {
        updaterGateway.UpdaterDialog(onDismiss = { showUpdaterDialog = false })
    }
    if (showPrivacy) {
        PrivacyPolicyDialog(onDismiss = { showPrivacy = false })
    }
    // Evita variavel nao usada em builds sem GitHub: mantem referencia ao contexto.
    @Suppress("UNUSED_EXPRESSION") context
}
