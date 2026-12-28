package io.pureg.launcher.ui.themes.nothing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.components.LockScreenRenderModel
import io.pureg.launcher.ui.components.WeatherConditionIcon
import io.pureg.launcher.ui.theme.LocalNothingDotMatrixClockEnabled
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGVisualScheme
import kotlinx.coroutines.delay

/**
 * Protetor de ecrã (ecrã de bloqueio) do tema **PureG Nothing** (Stitch `nothing_os_screensaver`):
 * relógio dot-matrix gigante centrado sobre a grelha técnica `6%` (aplicada no overlay),
 * data em letra matricial, indicador de segundos com 4 pontos (ativo em `#D71921`),
 * topo técnico mono e rodapé discreto com a dica real de desbloqueio por BACK.
 * Saída continua a ser exclusivamente `KEYCODE_BACK` (mantida no `PureGScreensaverOverlay`).
 */
@Composable
internal fun NothingScreensaver(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberNothingDotTokens()
    val dotClockEnabled = LocalNothingDotMatrixClockEnabled.current

    var secondSlot by remember { mutableIntStateOf(0) }
    LaunchedEffect(model.showClock) {
        if (model.showClock) {
            while (true) {
                secondSlot = ((System.currentTimeMillis() / 1000L / 15L) % 4L).toInt()
                delay(1_000L)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 32.dp),
    ) {
        val chipShape = nothingChipShape(scheme)
        val topPlateBg = if (scheme.isDay) Color.White.copy(alpha = 0.56f) else Color.Black.copy(alpha = 0.62f)
        val topPlateBorder = if (scheme.isDay) scheme.sheetBorder else Color.White.copy(alpha = 0.16f)
        val topPlateText = if (scheme.isDay) scheme.onSurface else Color.White
        if (model.hasHud) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .background(topPlateBg, chipShape)
                        .border(1.dp, topPlateBorder, chipShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DotIndicator(color = tokens.focusDot, sizeDp = 8.dp)
                    NothingMonoLabel(
                        text = stringResource(R.string.screensaver_locked_badge),
                        color = topPlateText,
                        fontSizeSp = 12,
                    )
                }
                (model.weatherFullLine ?: model.weatherCityText)?.let { weather ->
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = 520.dp)
                            .padding(start = 16.dp)
                            .background(topPlateBg, chipShape)
                            .border(1.dp, topPlateBorder, chipShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WeatherConditionIcon(
                            condition = model.weatherCondition,
                            isNight = model.weatherIsNight,
                            tint = topPlateText,
                            modifier = Modifier.size(15.dp),
                        )
                        NothingMonoLabel(
                            text = weather,
                            color = topPlateText,
                            fontSizeSp = 12,
                        )
                    }
                }
            }
        }
        val centerPlateBg = if (scheme.isDay) {
            Color.White.copy(alpha = 0.50f)
        } else {
            Color.Black.copy(alpha = 0.56f)
        }
        val centerPlateBorder = if (scheme.isDay) {
            scheme.sheetBorder
        } else {
            Color.White.copy(alpha = 0.14f)
        }
        val heroTextShadow = if (scheme.isDay) {
            null
        } else {
            Shadow(
                color = Color.Black.copy(alpha = 0.85f),
                offset = Offset(0f, 2f),
                blurRadius = 10f,
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .background(centerPlateBg, nothingPanelShape(scheme))
                .border(1.dp, centerPlateBorder, nothingPanelShape(scheme))
                .padding(horizontal = 36.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (model.showWeekday) {
                Text(
                    text = model.fullDateText.uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                        shadow = heroTextShadow,
                    ),
                    color = if (scheme.isDay) scheme.onSurface else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (model.showClock) {
                Text(
                    text = model.timeText,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = if (dotClockEnabled) scheme.displayFont else scheme.headlineFont,
                        fontFeatureSettings = "tnum",
                        fontWeight = if (dotClockEnabled) FontWeight.Normal else FontWeight.Bold,
                        fontSize = 112.sp,
                        lineHeight = 116.sp,
                        letterSpacing = 1.sp,
                        shadow = heroTextShadow,
                    ),
                    color = if (scheme.isDay) scheme.onSurface else Color.White,
                    maxLines = 1,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(4) { slot ->
                        DotIndicator(
                            color = if (slot == secondSlot) tokens.focusDot else scheme.surfaceContainerHighest,
                            sizeDp = 8.dp,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            horizontalArrangement = if (model.nowPlaying != null) Arrangement.SpaceBetween else Arrangement.Center,
            verticalAlignment = Alignment.Bottom,
        ) {
            model.nowPlaying?.let { media ->
                val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                val source = media.appLabel.ifBlank { media.artist }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 420.dp)
                        .padding(end = 24.dp)
                        .background(topPlateBg, nothingPanelShape(scheme))
                        .border(1.dp, topPlateBorder, nothingPanelShape(scheme))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DotIndicator(color = tokens.focusDot, sizeDp = 8.dp)
                        NothingMonoLabel(
                            text = stringResource(R.string.screensaver_now_playing_prefix, source),
                            color = if (scheme.isDay) scheme.onSurfaceVariant else Color.White.copy(alpha = 0.78f),
                            fontSizeSp = 11,
                        )
                    }
                    Text(
                        text = if (media.artist.isNotBlank()) "$title — ${media.artist}" else title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                            shadow = heroTextShadow,
                        ),
                        color = if (scheme.isDay) scheme.onSurface else Color.White,
                        textAlign = TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .background(
                        color = if (scheme.isDay) Color.White.copy(alpha = 0.80f) else Color.Black.copy(alpha = 0.68f),
                        shape = chipShape,
                    )
                    .border(
                        width = 1.dp,
                        color = if (scheme.isDay) scheme.sheetBorder else Color.White.copy(alpha = 0.16f),
                        shape = chipShape,
                    )
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                NothingMonoLabel(
                    text = stringResource(R.string.screensaver_exit_hint),
                    color = if (scheme.isDay) scheme.onSurface else Color.White,
                    fontSizeSp = 12,
                )
            }
        }
    }
}
