package io.pureg.launcher.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Diálogo do flavor `standard` para ativar a captura opcional do botão Home via Acessibilidade
 * sem desativar a launcher stock.
 */
@Composable
fun HomeButtonConfigDialog(
    config: HomeButtonConfig,
    onToggleIntercept: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onDismiss: () -> Unit,
    onDontShowAgain: (() -> Unit)? = null,
    onAccessibilityDisclosureDeclined: () -> Unit = {},
    onClosedFocusRequester: FocusRequester? = null,
) {
    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }
    val scheme = LocalPureGVisualScheme.current
    val firstFocusRequester = remember { FocusRequester() }
    val openAccessibilityFocusRequester = remember { FocusRequester() }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val target = if (!config.isServiceOperational) {
            openAccessibilityFocusRequester
        } else {
            firstFocusRequester
        }
        runCatching { target.requestFocus() }
    }

    // Três estados reais do serviço, para além do debloat nativo.
    val statusTitleRes = when {
        config.isEffectivelyActive -> R.string.home_button_status_active_title
        config.isZombie -> R.string.home_button_status_zombie_title
        config.isServiceEnabledInSystem -> R.string.home_button_status_paused_title
        else -> R.string.home_button_status_inactive_title
    }
    val statusDescRes = when {
        config.isEffectivelyActive -> R.string.home_button_status_active_desc
        config.isZombie -> R.string.home_button_status_zombie_desc
        config.isServiceEnabledInSystem -> R.string.home_button_status_paused_desc
        else -> R.string.home_button_status_inactive_desc
    }

    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 48.dp, vertical = 28.dp),
        ) {
            io.pureg.launcher.ui.glass.PureGGlassDialogSurface(
                modifier = Modifier.widthIn(min = 520.dp, max = 760.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.home_button_dialog_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.home_button_dialog_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }

                    PureGSectionCard(
                        title = stringResource(statusTitleRes),
                        description = stringResource(statusDescRes),
                        iconRes = R.drawable.ic_remote,
                        accentColor = if (config.isEffectivelyActive) {
                            scheme.success
                        } else {
                            scheme.primary
                        },
                        descriptionMaxLines = Int.MAX_VALUE,
                    )

                    PureGToggleRowCard(
                        title = stringResource(R.string.home_button_toggle_redirect),
                        subtitle = stringResource(R.string.home_button_toggle_redirect_desc),
                        checked = config.isInterceptEnabled,
                        onCheckedChange = onToggleIntercept,
                        iconRes = R.drawable.ic_remote,
                        modifier = Modifier.focusRequester(firstFocusRequester),
                    )

                    // Nota prioritária para o estado zombie pós-atualização do APK: o Android
                    // mantém o serviço listado mas não o religa; basta desligar e voltar a ligar.
                    if (config.isZombie) {
                        PureGSectionCard(
                            title = stringResource(R.string.home_button_zombie_tip_title),
                            description = stringResource(R.string.home_button_zombie_tip_desc),
                            iconRes = R.drawable.ic_restore,
                            accentColor = scheme.warning,
                            descriptionMaxLines = Int.MAX_VALUE,
                        )
                    }

                    val showSideloadApi33Tip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        BuildConfig.ENABLE_GITHUB_UPDATER &&
                        !config.isServiceOperational
                    if (showSideloadApi33Tip || (!config.isServiceEnabledInSystem && !config.isZombie)) {
                        PureGSectionCard(
                            title = stringResource(R.string.home_button_restricted_tip_title),
                            description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                stringResource(R.string.home_button_restricted_tip_desc_api33)
                            } else {
                                stringResource(R.string.home_button_restricted_tip_desc)
                            },
                            iconRes = R.drawable.ic_shield_clean,
                            descriptionMaxLines = Int.MAX_VALUE,
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PureGFilterChip(
                            label = stringResource(R.string.home_button_open_accessibility),
                            selected = !config.isServiceOperational,
                            onClick = { showAccessibilityDisclosure = true },
                            modifier = Modifier.focusRequester(openAccessibilityFocusRequester),
                        )
                        if (config.isZombie || !config.isServiceOperational) {
                            // Precisa de desligar/ligar a Acessibilidade, ou de permitir
                            // definições restritas em Info da App (Android 13/14 sideload).
                            PureGFilterChip(
                                label = stringResource(R.string.home_button_open_app_details),
                                selected = false,
                                onClick = onOpenAppDetailsSettings,
                            )
                        }
                        // Auditoria M4: opção explícita para o modal nunca mais bloquear
                        // arranques frios (o acesso manual continua nas Definições).
                        if (onDontShowAgain != null) {
                            PureGFilterChip(
                                label = stringResource(R.string.home_button_dont_show_again),
                                selected = false,
                                onClick = onDontShowAgain,
                            )
                        }
                        PureGFilterChip(
                            label = stringResource(R.string.app_menu_close),
                            selected = false,
                            onClick = { close() },
                        )
                    }
                }
            }
        }
    }

    if (showAccessibilityDisclosure) {
        AccessibilityDisclosureDialog(
            onAccept = {
                showAccessibilityDisclosure = false
                onOpenAccessibilitySettings()
            },
            onDecline = {
                showAccessibilityDisclosure = false
                onAccessibilityDisclosureDeclined()
            },
        )
    }
}
