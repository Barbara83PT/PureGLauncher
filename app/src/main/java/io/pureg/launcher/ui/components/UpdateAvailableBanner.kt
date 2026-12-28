package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.tv.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Banner discreto de atualização disponível (detetada pela verificação automática no
 * arranque, exclusiva do flavor `github` — a instância é gated por
 * `BuildConfig.ENABLE_GITHUB_UPDATER`). D-Pad: foco inicial em «Atualizar»,
 * navegação entre os dois chips e BACK = «Mais tarde». Tema-agnóstico: usa apenas
 * os tokens do esquema PureG ativo (Material tonal, Glass ou Nothing), sem marcas
 * de terceiros.
 */
@Composable
fun UpdateAvailableBanner(
    versionTag: String,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
    readyToInstall: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val updateFocus = remember { FocusRequester() }
    val cardShape = RoundedCornerShape(scheme.cardRadius)

    LaunchedEffect(Unit) {
        runCatching { updateFocus.requestFocus() }
    }

    BackHandler {
        onLater()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 27.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .background(scheme.cardSurface, cardShape)
                .border(BorderStroke(1.dp, scheme.sheetBorder), cardShape)
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = scheme.primary,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (readyToInstall) {
                            stringResource(R.string.updater_card_ready_summary, versionTag)
                        } else {
                            stringResource(R.string.updater_updating_to_version, versionTag)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.update_banner_desc),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 12.sp,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PureGFilterChip(
                    label = stringResource(
                        if (readyToInstall) {
                            R.string.updater_install_ready_button
                        } else {
                            R.string.update_banner_action_update
                        },
                    ),
                    selected = true,
                    onClick = onUpdate,
                    modifier = Modifier.focusRequester(updateFocus),
                )
                PureGFilterChip(
                    label = stringResource(R.string.update_banner_action_later),
                    selected = false,
                    onClick = onLater,
                )
            }
        }
    }
}

/**
 * Confirmação discreta pós-OTA exibida ao reabrir após uma subida de `versionCode`.
 */
@Composable
fun PostUpdateConfirmedBanner(
    fromVersion: String,
    toVersion: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val okFocus = remember { FocusRequester() }
    val cardShape = RoundedCornerShape(scheme.cardRadius)

    LaunchedEffect(Unit) {
        runCatching { okFocus.requestFocus() }
    }

    BackHandler {
        onDismiss()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 27.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .background(scheme.cardSurface, cardShape)
                .border(BorderStroke(1.dp, scheme.success.copy(alpha = 0.55f)), cardShape)
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = scheme.success,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.updater_post_update_confirmed, fromVersion, toVersion),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.updater_post_update_confirmed_desc),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 12.sp,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PureGFilterChip(
                    label = stringResource(R.string.app_menu_close),
                    selected = true,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(okFocus),
                )
            }
        }
    }
}
