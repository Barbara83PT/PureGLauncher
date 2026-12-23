package io.pureg.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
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
import io.pureg.launcher.R
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Painel lateral estilo TV objetivo de 2 estados (Ativo / Inativo + ação principal) para
 * configurar a captura opcional do botão Home via Acessibilidade sem substituir a launcher stock.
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
        onClosedFocusRequester.requestFocusAfterDismiss()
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

    val homeButtonContent: @Composable ColumnScope.() -> Unit = {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            item(key = "home_btn_status") {
                PureGSectionCard(
                    title = stringResource(statusTitleRes),
                    description = stringResource(statusDescRes),
                    iconRes = R.drawable.ic_remote,
                    accentColor = if (config.isEffectivelyActive) scheme.success else scheme.primary,
                    descriptionMaxLines = 3,
                )
            }

            item(key = "home_btn_toggle") {
                PureGToggleRowCard(
                    title = stringResource(R.string.home_button_toggle_redirect),
                    subtitle = stringResource(R.string.home_button_toggle_redirect_desc),
                    checked = config.isInterceptEnabled,
                    onCheckedChange = onToggleIntercept,
                    iconRes = R.drawable.ic_remote,
                    modifier = Modifier.focusRequester(firstFocusRequester),
                )
            }

            if (config.isZombie) {
                item(key = "home_btn_zombie_tip") {
                    PureGSectionCard(
                        title = stringResource(R.string.home_button_zombie_tip_title),
                        description = stringResource(R.string.home_button_zombie_tip_desc),
                        iconRes = R.drawable.ic_restore,
                        accentColor = scheme.warning,
                        descriptionMaxLines = 3,
                    )
                }
            }
        }
    }

    val homeButtonFooter: @Composable ColumnScope.() -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PureGFilterChip(
                label = stringResource(R.string.home_button_open_accessibility),
                selected = !config.isServiceOperational,
                onClick = { showAccessibilityDisclosure = true },
                modifier = Modifier.focusRequester(openAccessibilityFocusRequester),
            )
            if (config.isZombie || !config.isServiceOperational) {
                PureGFilterChip(
                    label = stringResource(R.string.home_button_open_app_details),
                    selected = false,
                    onClick = onOpenAppDetailsSettings,
                )
            }
            if (onDontShowAgain != null) {
                PureGFilterChip(
                    label = stringResource(R.string.home_button_dont_show_again),
                    selected = false,
                    onClick = onDontShowAgain,
                )
            }
            if (!scheme.profile.isNothing) {
                PureGFilterChip(
                    label = stringResource(R.string.app_menu_close),
                    selected = false,
                    onClick = { close() },
                )
            }
        }
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita;
        // BACK fecha (sem chip «Fechar» proeminente no rodapé).
        NothingOverlayCardShell(
            title = stringResource(R.string.home_button_dialog_title),
            subtitle = stringResource(R.string.home_button_dialog_desc),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = homeButtonFooter,
        ) {
            homeButtonContent()
        }
    } else {
        PureGSideSheet(
            title = stringResource(R.string.home_button_dialog_title),
            subtitle = stringResource(R.string.home_button_dialog_desc),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = homeButtonFooter,
        ) {
            homeButtonContent()
        }
    }

    if (showAccessibilityDisclosure) {
        AccessibilityDisclosureDialog(
            onClosedFocusRequester = openAccessibilityFocusRequester,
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
