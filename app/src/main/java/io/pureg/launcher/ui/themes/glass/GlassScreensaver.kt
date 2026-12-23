package io.pureg.launcher.ui.themes.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.components.LockScreenRenderModel
import io.pureg.launcher.ui.components.WeatherConditionIcon
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 1 — Protetor de ecrã exclusivo do tema `PureG Glass` (Stitch
 * `pureg_glass_screensaver_2`): painel de vidro tvOS no topo-esquerda com
 * relógio + data + meteorologia, bolha de bloqueio no topo-direita, pílula
 * `Premir Voltar para desbloquear` no fundo-esquerda e o cartão real de
 * `A Tocar Agora` no fundo-direita. O wallpaper mantém 100% de brilho.
 */
@Composable
internal fun PureGGlassScreensaver(
    model: LockScreenRenderModel,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current

    Box(modifier = modifier.fillMaxSize()) {
        if (model.hasHud) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .glassTvOsSurface(
                        tokens = tokens,
                        cornerRadius = GlassTvOsDimensions.panelRadius,
                        ultraLight = ultraLight,
                    )
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (model.showClock) {
                    Text(
                        text = model.timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = scheme.displayFont,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            fontSize = 48.sp,
                            lineHeight = 50.sp,
                        ),
                        color = tokens.text,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(44.dp)
                        .background(tokens.border),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (model.showWeekday) {
                        Text(
                            text = model.shortDateText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                            ),
                            color = tokens.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    model.weatherFullLine?.let { weather ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val weatherIconTint = when (model.weatherCondition) {
                                io.pureg.launcher.core.wallpaper.WeatherCondition.CLEAR -> when {
                                    model.weatherIsNight -> if (scheme.isDay) scheme.primary else Color(0xFFDCE6FF)
                                    scheme.isDay -> Color(0xFFB45309)
                                    else -> Color(0xFFFCD34D)
                                }
                                else -> if (scheme.isDay) scheme.primary else tokens.text
                            }
                            WeatherConditionIcon(
                                condition = model.weatherCondition,
                                isNight = model.weatherIsNight,
                                tint = weatherIconTint,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = weather,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 14.sp,
                                ),
                                color = tokens.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .glassTvOsSurface(
                    tokens = tokens,
                    cornerRadius = 999.dp,
                    ultraLight = ultraLight,
                    baseColor = tokens.pillBg,
                )
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = stringResource(R.string.screensaver_locked_badge),
                tint = scheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .glassTvOsSurface(
                    tokens = tokens,
                    cornerRadius = 999.dp,
                    ultraLight = ultraLight,
                    baseColor = tokens.cardHover,
                )
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.screensaver_exit_hint),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = tokens.text,
                maxLines = 1,
            )
        }

        model.nowPlaying?.let { media ->
            val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
            val sub = media.artist.ifBlank { media.appLabel }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .widthIn(max = 460.dp)
                    .glassTvOsSurface(
                        tokens = tokens,
                        cornerRadius = 999.dp,
                        ultraLight = ultraLight,
                        baseColor = tokens.glassBg,
                    )
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(scheme.primary.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = tokens.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (sub.isNotBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                            color = tokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
