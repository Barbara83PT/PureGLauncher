package io.pureg.launcher.ui.components

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.feature.screensaver.ScreensaverConfig
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.themes.glass.PureGGlassScreensaver
import io.pureg.launcher.ui.themes.nothing.NothingScreensaver
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal data class LockScreenRenderModel(
    val timeText: String,
    val shortDateText: String,
    val fullDateText: String,
    val dotDateText: String,
    val monoDateText: String,
    val temperatureText: String?,
    val weatherFullLine: String?,
    val weatherCityText: String?,
    val weatherCondition: WeatherCondition = WeatherCondition.CLEAR,
    val weatherIsNight: Boolean = false,
    val showClock: Boolean,
    val showWeekday: Boolean,
    val nowPlaying: NowPlayingState?,
) {
    val hasHud: Boolean
        get() = showClock || showWeekday || weatherFullLine != null
}

/**
 * Ecrã de Bloqueio / Protetor de Ecrã oficial com os 9 layouts exclusivos (Noite e Dia)
 * alinhados com os HTMLs de referência do Stitch:
 * - Wallpaper dinâmico a 100% de cores e brilho (sem escurecimento nem grayscale)
 * - Desbloqueio exclusivo no comando com a tecla **Voltar atrás** (`KEYCODE_BACK`)
 * - Legenda visual a indicar apenas a tecla Voltar.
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
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    val locale = Locale.getDefault()
    val scheme = LocalPureGVisualScheme.current

    var currentTime by remember { mutableStateOf(Instant.now().atZone(ZoneId.systemDefault())) }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            currentTime = Instant.now().atZone(ZoneId.systemDefault())
            val nowMs = System.currentTimeMillis()
            val delayMs = (60_000L - (nowMs % 60_000L)).coerceIn(1_000L, 60_000L)
            delay(delayMs)
        }
    }

    val timeText = remember(currentTime, locale) {
        currentTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }
    val shortDateText = remember(currentTime, locale) {
        currentTime.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
    val fullDateText = remember(currentTime, locale) {
        currentTime.format(DateTimeFormatter.ofPattern("EEEE, d MMM", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
    val dotDateText = remember(currentTime) {
        currentTime.format(DateTimeFormatter.ofPattern("dd.MM"))
    }
    val monoDateText = remember(currentTime) {
        currentTime.format(DateTimeFormatter.ofPattern("dd.MM.yy"))
    }

    val hasWeather = config.showWeather && weatherState.isConfigured && weatherState.temperatureCelsius != null
    val tempText = weatherState.temperatureCelsius?.takeIf { hasWeather }?.let { "$it°C" }
    val conditionLabel = if (hasWeather) stringResource(weatherState.conditionLabelRes()) else null
    val cityLabel = weatherState.cityName.takeIf { hasWeather && it.isNotBlank() }
    val weatherFullLine = if (tempText != null && conditionLabel != null) {
        if (cityLabel != null) "$tempText $conditionLabel · $cityLabel" else "$tempText $conditionLabel"
    } else {
        null
    }
    val weatherCompactCity = if (tempText != null) {
        if (cityLabel != null) "$tempText $cityLabel" else tempText
    } else {
        null
    }

    val model = LockScreenRenderModel(
        timeText = timeText,
        shortDateText = shortDateText,
        fullDateText = fullDateText,
        dotDateText = dotDateText,
        monoDateText = monoDateText,
        temperatureText = tempText,
        weatherFullLine = weatherFullLine,
        weatherCityText = weatherCompactCity,
        weatherCondition = weatherState.condition,
        weatherIsNight = weatherState.isNight,
        showClock = config.showClock,
        showWeekday = config.showWeekday,
        nowPlaying = nowPlaying?.takeIf { config.showNowPlaying },
    )

    val overlayContent: @Composable () -> Unit = {
        Box(
            modifier = modifier
                .fillMaxSize()
                .then(
                    if (transparentBackground) {
                        Modifier
                    } else {
                        Modifier.background(scheme.surfaceDim)
                    },
                )
                .then(
                    if (scheme.profile == PureGDesignProfile.NOTHING_DOT) {
                        Modifier.nothingDotMatrixBackground(scheme)
                    } else {
                        Modifier
                    },
                )
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    val keyCode = event.nativeKeyEvent.keyCode
                    when {
                        keyCode == KeyEvent.KEYCODE_BACK && event.type == KeyEventType.KeyDown -> {
                            onDismiss()
                            true
                        }
                        keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                            keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                            keyCode == KeyEvent.KEYCODE_VOLUME_MUTE -> false
                        else -> true
                    }
                }
                .pointerInput(onDismiss) {
                    detectTapGestures { onDismiss() }
                },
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
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp, vertical = 32.dp),
            ) {
                when (scheme.profile) {
                    PureGDesignProfile.MATERIAL_TONAL -> BloqueioMaterialTonal(model, scheme)
                    PureGDesignProfile.GLASS_CRISTAL -> PureGGlassScreensaver(model = model)
                    PureGDesignProfile.NOTHING_DOT -> NothingScreensaver(model = model, scheme = scheme)
                }
            }
        }
    }

    if (useDialog) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
        ) {
            overlayContent()
        }
    } else {
        overlayContent()
    }
}

@Composable
private fun BloqueioMaterialTonal(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    val ink = if (scheme.isDay) scheme.onSurface else androidx.compose.ui.graphics.Color.White
    val mutedInk = if (scheme.isDay) scheme.onSurfaceVariant else Color(0xFFDDE3EC)
    val nightShadow = if (scheme.isDay) {
        null
    } else {
        Shadow(
            color = Color.Black.copy(alpha = 0.82f),
            offset = Offset(0f, 2f),
            blurRadius = 10f,
        )
    }
    val exitHint = stringResource(R.string.screensaver_exit_hint)
    val dayPlateBg = Color.White.copy(alpha = 0.76f)
    val dayPlateBorder = Color.Black.copy(alpha = 0.08f)
    val dayPlateShape = RoundedCornerShape(24.dp)

    Box(modifier = Modifier.fillMaxSize()) {
        if (!scheme.isDay) {
            // Scrim inferior suave no modo Noite para garantir contraste sobre luzes/reflexos
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.36f),
                            1.0f to Color.Black.copy(alpha = 0.62f),
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .then(
                    if (scheme.isDay) {
                        Modifier
                            .padding(horizontal = 24.dp, vertical = 16.dp)
                            .background(dayPlateBg, dayPlateShape)
                            .border(1.dp, dayPlateBorder, dayPlateShape)
                            .padding(horizontal = 28.dp, vertical = 20.dp)
                    } else {
                        Modifier.padding(horizontal = 40.dp, vertical = 28.dp)
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (model.hasHud) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    if (model.showClock) {
                        Text(
                            text = model.timeText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = scheme.displayFont,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Light,
                                fontSize = 84.sp,
                                lineHeight = 86.sp,
                                shadow = nightShadow,
                            ),
                            color = ink,
                            maxLines = 1,
                        )
                    }
                    Column(
                        modifier = Modifier.padding(bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (model.showWeekday) {
                            Text(
                                text = model.shortDateText,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 22.sp,
                                    shadow = nightShadow,
                                ),
                                color = ink,
                                maxLines = 1,
                            )
                        }
                        model.weatherFullLine?.let { weather ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WeatherConditionIcon(
                                    condition = model.weatherCondition,
                                    isNight = model.weatherIsNight,
                                    tint = mutedInk,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = weather,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = scheme.bodyFont,
                                        fontSize = 18.sp,
                                        shadow = nightShadow,
                                    ),
                                    color = mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = mutedInk.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = exitHint,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                        shadow = nightShadow,
                    ),
                    color = mutedInk.copy(alpha = 0.90f),
                    maxLines = 1,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 40.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            model.nowPlaying?.let { media ->
                val mediaTitle = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                val sourceLabel = media.appLabel.ifBlank { stringResource(R.string.home_now_playing_title) }
                Column(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .then(
                            if (scheme.isDay) {
                                Modifier
                                    .background(dayPlateBg, RoundedCornerShape(18.dp))
                                    .border(1.dp, dayPlateBorder, RoundedCornerShape(18.dp))
                                    .padding(horizontal = 18.dp, vertical = 12.dp)
                            } else {
                                Modifier
                            },
                        ),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.screensaver_now_playing_prefix, sourceLabel).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            shadow = nightShadow,
                        ),
                        color = scheme.primary.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (media.artist.isNotBlank()) "$mediaTitle — ${media.artist}" else mediaTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp,
                            shadow = nightShadow,
                        ),
                        color = ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier.then(
                    if (scheme.isDay) {
                        Modifier
                            .background(dayPlateBg, CircleShape)
                            .border(1.dp, dayPlateBorder, CircleShape)
                            .padding(12.dp)
                    } else {
                        Modifier
                    },
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = stringResource(R.string.screensaver_locked_badge),
                    tint = if (scheme.isDay) scheme.onSurfaceVariant else mutedInk.copy(alpha = 0.80f),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun MediaBadgeIcon(
    media: NowPlayingState,
    containerColor: Color,
    contentColor: Color,
    shape: Shape,
    sizeDp: androidx.compose.ui.unit.Dp,
) {
    val artwork: Any? = media.artworkBitmap ?: media.artworkUri
    if (artwork != null) {
        val context = LocalContext.current
        val sizePx = with(LocalDensity.current) { sizeDp.roundToPx().coerceAtLeast(48) }
        val request = remember(artwork, sizePx) {
            if (artwork is android.graphics.Bitmap) {
                artwork
            } else {
                ImageRequest.Builder(context)
                    .data(artwork)
                    .size(sizePx, sizePx)
                    .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
                    .build()
            }
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            modifier = Modifier
                .size(sizeDp)
                .clip(shape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .background(containerColor, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_music_note),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
