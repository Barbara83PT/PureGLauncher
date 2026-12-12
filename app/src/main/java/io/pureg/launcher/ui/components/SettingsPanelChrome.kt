package io.pureg.launcher.ui.components

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Border
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Leitura leve do estado do sistema para o cabeçalho compacto das Definições.
 *
 * Feita **uma única vez** ao abrir o painel (sem polling agressivo nem wake locks):
 * memória via [ActivityManager.MemoryInfo] e armazenamento via [StatFs] no próprio
 * `Context`. Devolve valores já em GB para a UI não formatar por frame.
 */
@Immutable
data class SettingsSystemStatus(
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
) {
    val ramLabel: String get() = "RAM: %.1f / %.1f GB".format(ramUsedGb, ramTotalGb)
    val storageLabel: String get() = "Armazenamento: %.1f / %.1f GB".format(storageUsedGb, storageTotalGb)
}

fun readSettingsSystemStatus(context: Context): SettingsSystemStatus = runCatching {
    val activityManager = context.getSystemService(ActivityManager::class.java)
    val memoryInfo = ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }
    val totalBytes = memoryInfo.totalMem
    val usedBytes = (memoryInfo.totalMem - memoryInfo.availMem).coerceAtLeast(0L)

    val stat = StatFs(context.filesDir?.absolutePath ?: "/data")
    val storageTotal = stat.blockCountLong * stat.blockSizeLong
    val storageFree = stat.availableBlocksLong * stat.blockSizeLong
    val storageUsed = (storageTotal - storageFree).coerceAtLeast(0L)

    SettingsSystemStatus(
        ramUsedGb = bytesToGb(usedBytes),
        ramTotalGb = bytesToGb(totalBytes),
        storageUsedGb = bytesToGb(storageUsed),
        storageTotalGb = bytesToGb(storageTotal),
    )
}.getOrDefault(SettingsSystemStatus())

private fun bytesToGb(bytes: Long): Float = (bytes / 1_073_741_824.0).toFloat()

/**
 * Cabeçalho compacto do painel flutuante de Definições:
 * hora, data, meteorologia (quando configurada) e duas linhas discretas de estado
 * (`RAM: X / Y GB` e `Armazenamento: X / Y GB`).
 */
@Composable
fun SettingsPanelHeader(
    weatherLabel: String?,
    modifier: Modifier = Modifier,
    clockTickMillis: Long = System.currentTimeMillis(),
) {
    val locale = Locale.getDefault()
    val now = remember(clockTickMillis) {
        Instant.ofEpochMilli(clockTickMillis).atZone(ZoneId.systemDefault())
    }
    val timeText = remember(now, locale) {
        now.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }
    val dateText = remember(now, locale) {
        now.format(DateTimeFormatter.ofPattern("d MMM · EEE", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    var status by remember { mutableStateOf(SettingsSystemStatus()) }
    LaunchedEffect(Unit) {
        status = withContext(Dispatchers.Default) { readSettingsSystemStatus(context) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = PureGTokens.OnSurface,
                maxLines = 1,
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelLarge,
                color = PureGTokens.OnSurfaceSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (!weatherLabel.isNullOrBlank()) {
            Text(
                text = weatherLabel,
                style = MaterialTheme.typography.labelMedium,
                color = PureGTokens.OnSurfaceSecondary.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = status.ramLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
            color = PureGTokens.OnSurfaceSecondary.copy(alpha = 0.78f),
        )
        Text(
            text = status.storageLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
            color = PureGTokens.OnSurfaceSecondary.copy(alpha = 0.78f),
        )
    }
}

/**
 * Linha de versão/edição com o botão **Atualizar** inline.
 *
 * - Quando existe uma atualização publicada no GitHub, mostra uma cápsula compacta
 *   "Atualizar" focável (OK descarrega e instala de imediato).
 * - Caso contrário, mostra apenas "Verificar atualizações", também focável.
 */
@Composable
fun SettingsVersionRow(
    versionText: String,
    updateAvailable: Boolean,
    isChecking: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    isActionFocused: Boolean = false,
    actionFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    upFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    downFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    leftFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val layoutDirection = LocalLayoutDirection.current
    val shape = RoundedCornerShape(if (isNothing) 12.dp else 14.dp)
    val btnShape = RoundedCornerShape(if (isNothing) 8.dp else 10.dp)
    Row(
        modifier = modifier
            .background(scheme.cardSurface, shape)
            .border(1.dp, scheme.outlineVariant, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = versionText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = scheme.labelFont,
                fontWeight = FontWeight.SemiBold,
            ),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        Surface(
            onClick = onAction,
            modifier = Modifier
                .then(
                    if (actionFocusRequester != null) {
                        Modifier.focusRequester(actionFocusRequester)
                    } else {
                        Modifier
                    },
                )
                .focusProperties {
                    if (upFocusRequester != null) {
                        up = upFocusRequester
                    }
                    if (downFocusRequester != null) {
                        down = downFocusRequester
                    }
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = leftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = btnShape),
            colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                containerColor = if (updateAvailable) scheme.primaryContainer else scheme.surfaceContainerHigh,
                contentColor = if (updateAvailable) scheme.onPrimaryContainer else scheme.onSurface,
                focusedContainerColor = scheme.activeAccent,
                focusedContentColor = scheme.onActiveAccent,
            ),
            border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                border = Border(
                    BorderStroke(1.dp, scheme.outlineVariant),
                    shape = btnShape,
                ),
                focusedBorder = Border(
                    BorderStroke(2.dp, PureGTokens.BorderFocused),
                    shape = btnShape,
                ),
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_restore),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = when {
                        isChecking -> stringResource(R.string.settings_update_checking)
                        updateAvailable -> stringResource(R.string.settings_update_action)
                        else -> stringResource(R.string.settings_update_check)
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
            }
        }
    }
}
