package io.pureg.launcher.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.feature.screensaver.ScreensaverConfig
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.theme.PureGColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Protetor de ecrã OLED cinematográfico de ecrã inteiro.
 * Ativado ao carregar no botão Voltar no ecrã de início ou por inatividade.
 * Qualquer tecla do comando (D-Pad, OK, Voltar) ou clique fecha o protetor de ecrã.
 */
@Composable
fun PureGScreensaverOverlay(
    config: ScreensaverConfig,
    weatherState: WeatherState,
    nowPlaying: NowPlayingState?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dynamicWallpaperUri: String? = null,
    useDialog: Boolean = true,
    transparentBackground: Boolean = false,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val focusRequester = remember { FocusRequester() }
    val locale = Locale.getDefault()

    var currentTime by remember { mutableStateOf(Instant.now().atZone(ZoneId.systemDefault())) }
    var burnInCycle by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Atualização periódica do relógio e deslocamento anti burn-in
    LaunchedEffect(Unit) {
        while (isActive) {
            currentTime = Instant.now().atZone(ZoneId.systemDefault())
            burnInCycle = (burnInCycle + 1) % 4
            val nowMs = System.currentTimeMillis()
            val delayMs = (60_000L - (nowMs % 60_000L)).coerceIn(1_000L, 60_000L)
            delay(delayMs)
        }
    }

    val targetOffsetX = when (burnInCycle) {
        0 -> 0.dp
        1 -> 18.dp
        2 -> 6.dp
        else -> 24.dp
    }
    val targetOffsetY = when (burnInCycle) {
        0 -> 0.dp
        1 -> 8.dp
        2 -> 20.dp
        else -> 12.dp
    }
    val animatedOffsetX by animateDpAsState(
        targetValue = targetOffsetX,
        animationSpec = tween(durationMillis = 1000),
        label = "screensaverBurnInX",
    )
    val animatedOffsetY by animateDpAsState(
        targetValue = targetOffsetY,
        animationSpec = tween(durationMillis = 1000),
        label = "screensaverBurnInY",
    )

    val timeText = remember(currentTime, locale) {
        currentTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }
    val dateText = remember(currentTime, locale) {
        currentTime.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    val overlayContent: @Composable () -> Unit = {
        Box(
            modifier = modifier
                .fillMaxSize()
                .then(
                    if (transparentBackground) {
                        Modifier.background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.58f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.52f),
                            ),
                        )
                    } else {
                        Modifier.background(Color.Black)
                    },
                )
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            if (!transparentBackground && dynamicWallpaperUri != null) {
                val request = remember(dynamicWallpaperUri) {
                    ImageRequest.Builder(context)
                        .data(dynamicWallpaperUri)
                        .size(1280, 720)
                        .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
                        .allowRgb565(true)
                        .allowHardware(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.38f,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(56.dp)
                    .offset(x = animatedOffsetX, y = animatedOffsetY),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (config.showClock) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.Light,
                            fontSize = 64.sp,
                            letterSpacing = (-1).sp,
                        ),
                        color = Color.White,
                    )
                }

                if (config.showWeekday) {
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = 20.sp,
                        ),
                        color = PureGColors.OnSurfaceMuted,
                    )
                }

                if (config.showWeather) {
                    val temp = weatherState.temperatureCelsius
                    if (weatherState.isConfigured && temp != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_weather),
                                contentDescription = null,
                                tint = PureGColors.Primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(
                                    R.string.weather_temp_format,
                                    temp,
                                    stringResource(weatherState.conditionLabelRes()),
                                    weatherState.cityName,
                                ),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                ),
                                color = PureGColors.Primary,
                            )
                        }
                    }
                }

                if (config.showNowPlaying && nowPlaying != null) {
                    ScreensaverNowPlayingCard(
                        nowPlaying = nowPlaying,
                        modifier = Modifier.widthIn(max = 480.dp),
                    )
                }
            }
        }
    }

    if (useDialog) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            overlayContent()
        }
    } else {
        overlayContent()
    }
}

@Composable
private fun ScreensaverNowPlayingCard(
    nowPlaying: NowPlayingState,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(16.dp)

    Surface(
        modifier = modifier.padding(top = 8.dp),
        shape = cardShape,
        colors = SurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer.copy(alpha = 0.85f),
            contentColor = PureGColors.OnSurface,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val artwork: Any? = nowPlaying.artworkBitmap ?: nowPlaying.artworkUri
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(PureGColors.SurfaceLow, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_music_note),
                        contentDescription = null,
                        tint = PureGColors.Secondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = nowPlaying.title.ifBlank { stringResource(R.string.home_now_playing_title) },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                    ),
                    color = PureGColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = if (nowPlaying.artist.isNotBlank()) {
                    stringResource(
                        R.string.now_playing_source_format,
                        nowPlaying.artist,
                        nowPlaying.appLabel,
                    )
                } else {
                    nowPlaying.appLabel
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = PureGColors.OnSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
