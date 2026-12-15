package io.pureg.launcher.ui.components

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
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
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.feature.screensaver.ScreensaverConfig
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.theme.prismaGlassBrush
import io.pureg.launcher.ui.theme.prismaNavBrush
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private data class LockScreenRenderModel(
    val timeText: String,
    val shortDateText: String,
    val fullDateText: String,
    val dotDateText: String,
    val monoDateText: String,
    val temperatureText: String?,
    val weatherFullLine: String?,
    val weatherCityText: String?,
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
                    PureGDesignProfile.MATERIAL_EXPRESSIVE -> BloqueioMaterialExpressive(model, scheme)
                    PureGDesignProfile.MATERIAL_OLED -> BloqueioMaterialOled(model, scheme)
                    PureGDesignProfile.GLASS_MONOCHROME -> BloqueioGlassMonochrome(model, scheme)
                    PureGDesignProfile.GLASS_CRISTAL -> BloqueioGlassCristal(model, scheme)
                    PureGDesignProfile.GLASS_PRISMA -> BloqueioGlassPrisma(model, scheme)
                    PureGDesignProfile.NOTHING_DOT -> BloqueioNothingDot(model, scheme)
                    PureGDesignProfile.NOTHING_GLYPH -> BloqueioNothingGlyph(model, scheme)
                    PureGDesignProfile.NOTHING_MONO -> BloqueioNothingMono(model, scheme)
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

private fun lockCardBg(scheme: PureGVisualScheme): Color = when {
    scheme.profile.isGlass && scheme.isDay -> scheme.surfaceContainerLowest.copy(alpha = 0.78f)
    scheme.profile.isGlass -> scheme.surface.copy(alpha = 0.62f)
    scheme.profile == PureGDesignProfile.MATERIAL_OLED || scheme.profile.isNothing ->
        scheme.surfaceDim.copy(alpha = 0.92f)
    scheme.profile == PureGDesignProfile.MATERIAL_EXPRESSIVE ->
        scheme.surfaceContainerHigh.copy(alpha = 0.95f)
    else -> scheme.surfaceContainerLow.copy(alpha = 0.95f)
}

@Composable
private fun LockHintPill(
    scheme: PureGVisualScheme,
    modifier: Modifier = Modifier,
    compactBadgeText: Boolean = false,
) {
    val bg = lockCardBg(scheme)
    val shape = if (scheme.profile == PureGDesignProfile.NOTHING_MONO) {
        RoundedCornerShape(8.dp)
    } else {
        CircleShape
    }
    val borderColor = if (scheme.profile.isGlass) {
        if (scheme.isDay) Color.White.copy(alpha = 0.80f) else scheme.onSurface.copy(alpha = 0.25f)
    } else {
        scheme.outlineVariant.copy(alpha = 0.70f)
    }

    Row(
        modifier = modifier
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!compactBadgeText) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = if (scheme.profile.isMaterial) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = stringResource(
                if (compactBadgeText) R.string.screensaver_back_badge else R.string.screensaver_exit_hint,
            ),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = if (scheme.profile.isNothing) scheme.labelFont else scheme.bodyFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun BloqueioMaterialTonal(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    val bg = lockCardBg(scheme)
    val border = scheme.outlineVariant.copy(alpha = 0.50f)

    Box(modifier = Modifier.fillMaxSize()) {
        if (model.hasHud) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(bg, RoundedCornerShape(16.dp))
                    .border(1.dp, border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (model.showClock) {
                    Text(
                        text = model.timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = scheme.displayFont,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            fontSize = 54.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }
                if (model.showClock && (model.showWeekday || model.weatherFullLine != null)) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(44.dp)
                            .background(scheme.outlineVariant.copy(alpha = 0.60f)),
                    )
                }
                if (model.showWeekday || model.weatherFullLine != null) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (model.showWeekday) {
                            Text(
                                text = model.shortDateText,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = scheme.onSurface,
                            )
                        }
                        model.weatherFullLine?.let { weather ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_weather),
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = weather,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .background(bg, CircleShape)
                .border(1.dp, border, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = stringResource(R.string.screensaver_locked_badge),
                tint = scheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }

        LockHintPill(
            scheme = scheme,
            modifier = Modifier.align(Alignment.BottomStart),
        )

        model.nowPlaying?.let { media ->
            val mediaTitle = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
            val sourceLabel = media.appLabel.ifBlank { stringResource(R.string.home_now_playing_title) }
            val accentBarFraction = if (media.isPlaying) 1.0f else 0.35f
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .width(320.dp)
                    .background(bg, RoundedCornerShape(16.dp))
                    .border(1.dp, border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MediaBadgeIcon(
                        media = media,
                        containerColor = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                        shape = RoundedCornerShape(scheme.cardRadius),
                        sizeDp = 44.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.screensaver_now_playing_prefix, sourceLabel).uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = scheme.labelFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (media.artist.isNotBlank()) "$mediaTitle — ${media.artist}" else mediaTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = scheme.bodyFont,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(accentBarFraction)
                            .clip(CircleShape)
                            .background(scheme.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun BloqueioMaterialExpressive(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    val bg = lockCardBg(scheme)
    val border = scheme.outlineVariant.copy(alpha = 0.50f)

    Box(modifier = Modifier.fillMaxSize()) {
        if (model.showWeekday || model.temperatureText != null) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (model.showWeekday) {
                    Text(
                        text = model.fullDateText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.onSurface,
                        modifier = Modifier
                            .background(bg, CircleShape)
                            .border(1.dp, border, CircleShape)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
                model.temperatureText?.let { temp ->
                    Row(
                        modifier = Modifier
                            .background(scheme.primary, CircleShape)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = temp,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.onPrimary,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.align(Alignment.BottomStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (model.showClock) {
                Text(
                    text = model.timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = scheme.displayFont,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                        fontSize = 54.sp,
                    ),
                    color = scheme.onSurface,
                    modifier = Modifier
                        .background(bg, CircleShape)
                        .border(2.dp, scheme.primary, CircleShape)
                        .padding(horizontal = 28.dp, vertical = 14.dp),
                )
            }
            model.nowPlaying?.let { media ->
                val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                val sub = media.artist.ifBlank { media.appLabel }
                Row(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .background(scheme.tertiaryContainer, CircleShape)
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_music_note),
                        contentDescription = null,
                        tint = scheme.onTertiaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                                color = scheme.onTertiaryContainer.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        LockHintPill(
            scheme = scheme,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Composable
private fun BloqueioMaterialOled(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    val bg = lockCardBg(scheme)
    val neutralBorder = scheme.outlineVariant.copy(alpha = 0.70f)

    Box(modifier = Modifier.fillMaxSize()) {
        if (model.showClock || model.showWeekday) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(bg, RoundedCornerShape(scheme.cardRadius))
                    .border(1.dp, scheme.primary.copy(alpha = 0.70f), RoundedCornerShape(scheme.cardRadius))
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (model.showClock) {
                    Text(
                        text = model.timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = scheme.displayFont,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            fontSize = 56.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }
                if (model.showWeekday) {
                    Text(
                        text = model.shortDateText.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = scheme.primary,
                    )
                }
            }
        }

        model.weatherCityText?.let { weather ->
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(bg, CircleShape)
                    .border(1.dp, neutralBorder, CircleShape)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_weather),
                    contentDescription = null,
                    tint = scheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = weather,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.bodyFont),
                    color = scheme.onSurface,
                )
            }
        }

        Row(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            model.nowPlaying?.let { media ->
                val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                val source = media.artist.ifBlank { media.appLabel }
                Row(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .background(bg, CircleShape)
                        .border(1.dp, neutralBorder, CircleShape)
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_circle),
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (source.isNotBlank()) "$title  ·  $source" else title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            LockHintPill(scheme = scheme)
        }
    }
}

@Composable
private fun BloqueioGlassMonochrome(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    val bg = lockCardBg(scheme)
    val border = if (scheme.isDay) Color.White.copy(alpha = 0.80f) else scheme.onSurface.copy(alpha = 0.25f)

    Box(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.screensaver_locked_badge),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = scheme.labelFont,
                fontWeight = FontWeight.Medium,
            ),
            color = scheme.onSurface,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .background(bg, CircleShape)
                .border(1.dp, border, CircleShape)
                .padding(horizontal = 16.dp, vertical = 7.dp),
        )

        if (model.hasHud) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(bg, RoundedCornerShape(20.dp))
                    .border(1.dp, border, RoundedCornerShape(20.dp))
                    .padding(horizontal = 38.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (model.showClock) {
                    Text(
                        text = model.timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = scheme.displayFont,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            fontSize = 68.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }
                if (model.showWeekday || model.weatherFullLine != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (model.showWeekday) {
                            Text(
                                text = model.fullDateText,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.bodyFont),
                                color = scheme.onSurface,
                            )
                        }
                        if (model.showWeekday && model.weatherFullLine != null) {
                            Text("·", color = scheme.onSurface)
                        }
                        model.weatherFullLine?.let { weather ->
                            Icon(
                                painter = painterResource(R.drawable.ic_weather),
                                contentDescription = null,
                                tint = scheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = weather,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.bodyFont),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        model.nowPlaying?.let { media ->
            val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
            val source = media.appLabel.ifBlank { media.artist }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 520.dp)
                    .background(bg, CircleShape)
                    .border(1.dp, border, CircleShape)
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (source.isNotBlank()) "$title  |  $source" else title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        LockHintPill(
            scheme = scheme,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Composable
private fun BloqueioGlassCristal(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    val bg = lockCardBg(scheme)

    Box(modifier = Modifier.fillMaxSize()) {
        if (model.hasHud) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(236.dp)
                    .background(bg, CircleShape)
                    .border(2.dp, scheme.primary.copy(alpha = 0.50f), CircleShape)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                model.temperatureText?.let { temp ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = temp,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                            color = scheme.onSurface,
                        )
                    }
                }
                if (model.showClock) {
                    Text(
                        text = model.timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = scheme.displayFont,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            fontSize = 54.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }
                if (model.showWeekday) {
                    Text(
                        text = model.shortDateText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            model.nowPlaying?.let { media ->
                val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                val sub = media.artist.ifBlank { media.appLabel }
                Row(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .background(bg, CircleShape)
                        .border(1.dp, scheme.primary.copy(alpha = 0.40f), CircleShape)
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
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            LockHintPill(scheme = scheme)
        }
    }
}

@Composable
private fun BloqueioGlassPrisma(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxWidth()
                .background(lockCardBg(scheme), CircleShape)
                .background(prismaNavBrush(scheme.isDay), CircleShape)
                .border(1.3.dp, prismaGlassBrush(scheme.isDay), CircleShape)
                .padding(horizontal = 28.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (model.showClock) {
                    Text(
                        text = model.timeText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = scheme.displayFont,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            fontSize = 34.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }
                if (model.showWeekday) {
                    Text(
                        text = model.shortDateText,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.bodyFont),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            model.weatherCityText?.let { weather ->
                Row(
                    modifier = Modifier
                        .background(scheme.surface.copy(alpha = 0.50f), CircleShape)
                        .border(1.dp, scheme.primary.copy(alpha = 0.30f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_weather),
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = weather,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                        color = scheme.onSurface,
                        maxLines = 1,
                    )
                }
            }

            model.nowPlaying?.let { media ->
                val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                Row(
                    modifier = Modifier.widthIn(max = 320.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_circle),
                        contentDescription = null,
                        tint = scheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } ?: LockHintPill(scheme = scheme)
        }

        if (model.nowPlaying != null) {
            LockHintPill(
                scheme = scheme,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun BloqueioNothingDot(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    val bg = lockCardBg(scheme)
    val border = scheme.outlineVariant

    Box(modifier = Modifier.fillMaxSize()) {
        if (model.hasHud) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(bg, RoundedCornerShape(scheme.cardRadius))
                    .border(1.dp, border, RoundedCornerShape(scheme.cardRadius))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (model.showClock) {
                    Text(
                        text = model.timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = scheme.displayFont,
                            fontFeatureSettings = "tnum",
                            fontSize = 54.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }
                val meta = listOfNotNull(
                    model.dotDateText.takeIf { model.showWeekday },
                    model.weatherCityText?.uppercase(),
                ).joinToString(" // ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.labelFont,
                            letterSpacing = 0.7.sp,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }

        model.nowPlaying?.let { media ->
            val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
            val source = media.appLabel.ifBlank { media.artist }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .widthIn(max = 460.dp)
                    .background(bg, CircleShape)
                    .border(1.dp, border, CircleShape)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(scheme.error, CircleShape),
                )
                Column {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.displayFont,
                            letterSpacing = 0.6.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (source.isNotBlank()) {
                        Text(
                            text = source.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        LockHintPill(
            scheme = scheme,
            compactBadgeText = true,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Composable
private fun BloqueioNothingGlyph(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    val bg = lockCardBg(scheme)

    Box(modifier = Modifier.fillMaxSize()) {
        if (model.hasHud) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .background(bg, CircleShape)
                    .border(1.dp, scheme.primary.copy(alpha = 0.70f), CircleShape)
                    .padding(horizontal = 28.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(4.dp)
                        .background(scheme.primary, CircleShape),
                )
                if (model.showClock) {
                    Text(
                        text = model.timeText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = scheme.displayFont,
                            fontFeatureSettings = "tnum",
                            fontSize = 34.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }
                if (model.showWeekday) {
                    Text(
                        text = model.shortDateText.uppercase(),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.labelFont),
                        color = scheme.onSurfaceVariant,
                    )
                }
                model.weatherFullLine?.let { weather ->
                    Text(
                        text = weather.uppercase(),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.labelFont),
                        color = scheme.primary,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(4.dp)
                        .background(scheme.tertiary, CircleShape),
                )
            }
        }

        model.nowPlaying?.let { media ->
            val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
            val source = media.appLabel.ifBlank { media.artist }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 520.dp)
                    .background(bg, CircleShape)
                    .border(1.dp, scheme.tertiary.copy(alpha = 0.60f), CircleShape)
                    .padding(horizontal = 22.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = scheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.headlineFont),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (source.isNotBlank()) {
                    Text(
                        text = source.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }

        LockHintPill(
            scheme = scheme,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Composable
private fun BloqueioNothingMono(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
) {
    val bg = lockCardBg(scheme)
    val border = scheme.onSurface.copy(alpha = 0.35f)
    val boxShape = RoundedCornerShape(8.dp)

    Box(modifier = Modifier.fillMaxSize()) {
        val parts = buildList {
            if (model.showClock) add("[${model.timeText}]")
            model.temperatureText?.let { add("[$it]") }
            if (model.showWeekday) add("[${model.monoDateText}]")
        }
        if (parts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(bg, boxShape)
                    .border(1.dp, border, boxShape)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = parts.joinToString(" · "),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = scheme.labelFont,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                    ),
                    color = scheme.onSurface,
                )
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            model.nowPlaying?.let { media ->
                val title = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                val source = media.appLabel.ifBlank { stringResource(R.string.home_now_playing_title) }.uppercase()
                Row(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .background(bg, boxShape)
                        .border(1.dp, border, boxShape)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "[$source]",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                        color = scheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (media.artist.isNotBlank()) {
                            "${title.uppercase()} — ${media.artist.uppercase()}"
                        } else {
                            title.uppercase()
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.labelFont),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            LockHintPill(
                scheme = scheme,
                compactBadgeText = true,
            )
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
