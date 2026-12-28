package io.pureg.launcher.ui.components

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.feature.screensaver.ScreensaverConfig
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal const val AMBIENT_HORIZONTAL_MARGIN_DP = 48f
internal const val AMBIENT_BOTTOM_MARGIN_DP = 40f
internal const val AMBIENT_PILL_MIN_GAP_DP = 24f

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
 * Tokens visuais únicos partilhados entre o `PureGDreamService` (inatividade do sistema) e o
 * `PureGAmbientScreensaverContent` (tecla Voltar no ecrã inicial / pré-visualização nas Definições).
 */
internal data class AmbientScreensaverStyleSpec(
    val surfaceColorArgb: Int,
    val borderColorArgb: Int,
    val plaqueRadiusDp: Float,
    val pillRadiusDp: Float,
    val badgeBgColorArgb: Int,
    val badgeBorderColorArgb: Int,
    val badgeRadiusDp: Float,
    val badgeIconTintArgb: Int,
    val primaryTextColorArgb: Int,
    val secondaryTextColorArgb: Int,
    val showNothingDot: Boolean,
    val nothingDotColorArgb: Int,
)

internal fun resolveAmbientScreensaverStyle(
    profile: PureGDesignProfile,
    scheme: PureGVisualScheme,
): AmbientScreensaverStyleSpec {
    val surfaceColorArgb = when {
        profile.isGlass && scheme.isDay -> 0x78FFFFFF.toInt()
        profile.isGlass -> 0xC2121826.toInt()
        profile.isNothing && scheme.isDay -> 0x80FAFAFC.toInt()
        profile.isNothing -> 0xBD0B0B0D.toInt()
        scheme.isDay -> 0x88FFFFFF.toInt()
        else -> 0x991E1F20.toInt()
    }
    val borderColorArgb = when {
        profile.isGlass && scheme.isDay -> 0x73FFFFFF.toInt()
        profile.isGlass -> 0x33FFFFFF
        scheme.isDay -> 0x1A000000
        else -> scheme.outlineVariant.copy(alpha = 0.40f).toArgb()
    }
    return AmbientScreensaverStyleSpec(
        surfaceColorArgb = surfaceColorArgb,
        borderColorArgb = borderColorArgb,
        plaqueRadiusDp = when {
            profile.isNothing -> 14f
            profile.isGlass -> 28f
            else -> 18f
        },
        pillRadiusDp = 999f,
        badgeBgColorArgb = scheme.primaryContainer.toArgb(),
        badgeBorderColorArgb = scheme.primary.copy(alpha = 0.45f).toArgb(),
        badgeRadiusDp = if (profile.isNothing) 8f else 999f,
        badgeIconTintArgb = scheme.onPrimaryContainer.toArgb(),
        primaryTextColorArgb = scheme.onSurface.toArgb(),
        secondaryTextColorArgb = scheme.onSurfaceVariant.toArgb(),
        showNothingDot = profile == PureGDesignProfile.NOTHING_DOT,
        nothingDotColorArgb = scheme.primary.toArgb(),
    )
}

internal data class AmbientPillMaxWidthsDp(
    val weatherMaxWidthDp: Float,
    val mediaMaxWidthDp: Float,
)

/**
 * Calcula larguras máximas seguras para as pílulas inferiores (meteorologia à esquerda e música
 * à direita) garantindo um intervalo mínimo de `24.dp` sem sobreposição em 720p, 1080p ou 4K.
 */
internal fun resolveAmbientPillMaxWidthsDp(
    availableWidthDp: Float,
    hasWeather: Boolean,
    hasMedia: Boolean,
): AmbientPillMaxWidthsDp {
    val safeAvailable = availableWidthDp.coerceAtLeast(320f)
    val gapReserve = if (hasWeather && hasMedia) AMBIENT_PILL_MIN_GAP_DP else 0f
    val usable = (safeAvailable - AMBIENT_HORIZONTAL_MARGIN_DP * 2f - gapReserve).coerceAtLeast(160f)
    return when {
        hasWeather && hasMedia -> AmbientPillMaxWidthsDp(
            weatherMaxWidthDp = minOf(380f, usable * 0.44f),
            mediaMaxWidthDp = minOf(420f, usable * 0.56f),
        )
        hasWeather -> AmbientPillMaxWidthsDp(
            weatherMaxWidthDp = minOf(520f, usable),
            mediaMaxWidthDp = 0f,
        )
        hasMedia -> AmbientPillMaxWidthsDp(
            weatherMaxWidthDp = 0f,
            mediaMaxWidthDp = minOf(480f, usable),
        )
        else -> AmbientPillMaxWidthsDp(0f, 0f)
    }
}

/**
 * Ecrã Ambiente / Protetor de Ecrã unificado nos 3 temas (Material, Glass, Nothing) com o
 * mesmo layout limpo do `PureGDreamService`:
 * - Placa arredondada centrada no topo (hora + data em maiúsculas);
 * - Pílula meteorológica em baixo à esquerda;
 * - Pílula de media em baixo à direita com ícone circular + título + artista/app;
 * - Centro do céu/fundo dinâmico 100% desimpedido;
 * - Desbloqueio exclusivo no comando com a tecla **Voltar atrás** (`KEYCODE_BACK`);
 * - Respeita `ON_STOP` (pausa relógio e marquee) e o perfil `Estático (≤ 2 GB)`.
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusRequester = remember { FocusRequester() }
    val locale = Locale.getDefault()
    val scheme = LocalPureGVisualScheme.current
    val isAnimated = !LocalPerformanceProfile.current.ultraLightActive

    var currentTime by remember { mutableStateOf(Instant.now().atZone(ZoneId.systemDefault())) }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                currentTime = Instant.now().atZone(ZoneId.systemDefault())
                val nowMs = System.currentTimeMillis()
                val delayMs = (60_000L - (nowMs % 60_000L)).coerceIn(1_000L, 60_000L)
                delay(delayMs)
            }
        }
    }

    val timeText = remember(currentTime, locale) {
        currentTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }
    val shortDateText = remember(currentTime, locale) {
        currentTime.format(DateTimeFormatter.ofPattern("EEEE · d MMMM", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
    val fullDateText = remember(currentTime, locale) {
        currentTime.format(DateTimeFormatter.ofPattern("EEEE · d MMMM", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
    val dotDateText = remember(currentTime) {
        currentTime.format(DateTimeFormatter.ofPattern("dd.MM"))
    }
    val monoDateText = remember(currentTime) {
        currentTime.format(DateTimeFormatter.ofPattern("dd.MM.yy"))
    }

    val hasWeather = config.showWeather && weatherState.isConfigured && weatherState.temperatureCelsius != null
    val tempValue = weatherState.temperatureCelsius
    val tempText = if (hasWeather && tempValue != null) "$tempValue°C" else null
    val conditionLabel = if (hasWeather) stringResource(weatherState.conditionLabelRes()) else null
    val cityLabel = weatherState.cityName.takeIf { hasWeather && it.isNotBlank() }
    val weatherFullLine = if (hasWeather && tempValue != null && conditionLabel != null) {
        if (cityLabel != null) {
            stringResource(R.string.weather_temp_format, tempValue, conditionLabel, cityLabel)
        } else {
            "$tempValue°C $conditionLabel"
        }
    } else {
        null
    }
    val weatherCompactCity = if (tempText != null) {
        if (cityLabel != null) "$tempText $cityLabel" else tempText
    } else {
        null
    }

    val activeNowPlaying = nowPlaying?.takeIf { config.showNowPlaying }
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
        nowPlaying = activeNowPlaying,
    )

    // Relógio linear único para o marquee GPU das 2 linhas da pílula de música (pausa em ON_STOP).
    val marqueeSubtitle = remember(activeNowPlaying?.artist, activeNowPlaying?.appLabel) {
        val media = activeNowPlaying ?: return@remember ""
        if (media.artist.isNotBlank()) "${media.artist} · ${media.appLabel}" else media.appLabel
    }
    val trackKey = remember(activeNowPlaying?.title, marqueeSubtitle) {
        (activeNowPlaying?.title.orEmpty()) to marqueeSubtitle
    }
    val marqueeScrollSeconds = remember { mutableFloatStateOf(0f) }
    var lastTrackKey by remember { mutableStateOf<Pair<String, String>?>(null) }
    var initialPauseDone by remember { mutableStateOf(false) }
    val shouldRunMarquee = isAnimated && activeNowPlaying?.isPlaying == true

    LaunchedEffect(trackKey, shouldRunMarquee, lifecycleOwner) {
        if (shouldResetMarqueeOnTrackChange(lastTrackKey, trackKey)) {
            lastTrackKey = trackKey
            marqueeScrollSeconds.floatValue = 0f
            initialPauseDone = false
        }
        if (!shouldRunMarquee) {
            marqueeScrollSeconds.floatValue = 0f
            initialPauseDone = false
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!initialPauseDone) {
                delay(MARQUEE_INITIAL_PAUSE_MS)
                initialPauseDone = true
            }
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos == 0L) {
                        lastNanos = frameNanos
                    } else {
                        val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        lastNanos = frameNanos
                        marqueeScrollSeconds.floatValue += dtSec
                    }
                }
            }
        }
    }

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

            val profileStyle = when (scheme.profile) {
                PureGDesignProfile.MATERIAL_TONAL -> resolveAmbientScreensaverStyle(PureGDesignProfile.MATERIAL_TONAL, scheme)
                PureGDesignProfile.GLASS_CRISTAL -> resolveAmbientScreensaverStyle(PureGDesignProfile.GLASS_CRISTAL, scheme)
                PureGDesignProfile.NOTHING_DOT -> resolveAmbientScreensaverStyle(PureGDesignProfile.NOTHING_DOT, scheme)
            }

            PureGAmbientScreensaverContent(
                model = model,
                scheme = scheme,
                style = profileStyle,
                shouldRunMarquee = shouldRunMarquee,
                marqueeScrollSecondsState = marqueeScrollSeconds,
            )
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

/**
 * Layout visual único e limpo do protetor de ecrã (espelhando fielmente `dream_screensaver.xml`
 * e `PureGDreamService`): placa do relógio/data centrada no topo, pílula meteorológica em baixo
 * à esquerda e pílula de media em baixo à direita com proteção matemática contra sobreposição.
 */
@Composable
internal fun PureGAmbientScreensaverContent(
    model: LockScreenRenderModel,
    scheme: PureGVisualScheme,
    style: AmbientScreensaverStyleSpec,
    shouldRunMarquee: Boolean,
    marqueeScrollSecondsState: State<Float>,
    modifier: Modifier = Modifier,
) {
    val isNothingDot = style.showNothingDot
    val surfaceColor = Color(style.surfaceColorArgb)
    val borderColor = Color(style.borderColorArgb)
    val primaryTextColor = Color(style.primaryTextColorArgb)
    val secondaryTextColor = Color(style.secondaryTextColorArgb)
    val plaqueShape = RoundedCornerShape(style.plaqueRadiusDp.dp)
    val pillShape = RoundedCornerShape(style.pillRadiusDp.dp)
    val badgeShape = RoundedCornerShape(style.badgeRadiusDp.dp)

    val clockFont = scheme.displayFont
    val weekdayFont = if (isNothingDot) scheme.labelFont else scheme.bodyFont
    val weatherFont = if (isNothingDot) scheme.labelFont else scheme.bodyFont
    val mediaTitleFont = when {
        isNothingDot -> scheme.headlineFont
        scheme.profile.isGlass -> scheme.displayFont
        else -> scheme.headlineFont
    }
    val mediaSubtitleFont = if (isNothingDot) scheme.labelFont else scheme.bodyFont

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val weatherLine = model.weatherFullLine
        val media = model.nowPlaying
        val pillMaxWidths = resolveAmbientPillMaxWidthsDp(
            availableWidthDp = maxWidth.value,
            hasWeather = weatherLine != null,
            hasMedia = media != null,
        )

        // Placa arredondada centrada no topo (Hora + Data em maiúsculas)
        if (model.showClock || model.showWeekday) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp, start = AMBIENT_HORIZONTAL_MARGIN_DP.dp, end = AMBIENT_HORIZONTAL_MARGIN_DP.dp)
                    .background(surfaceColor, plaqueShape)
                    .border(1.dp, borderColor, plaqueShape)
                    .padding(start = 42.dp, top = 18.dp, end = 42.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (model.showClock) {
                    Text(
                        text = model.timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = clockFont,
                            fontFeatureSettings = "tnum",
                            fontWeight = when {
                                isNothingDot -> FontWeight.Normal
                                scheme.profile.isMaterial -> FontWeight.SemiBold
                                else -> FontWeight.Light
                            },
                            fontSize = 78.sp,
                            lineHeight = 82.sp,
                            letterSpacing = 1.56.sp,
                        ),
                        color = primaryTextColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (model.showWeekday) {
                    Text(
                        text = model.fullDateText.uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = weekdayFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 17.sp,
                            letterSpacing = 0.85.sp,
                        ),
                        color = secondaryTextColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (model.showClock) Modifier.padding(top = 6.dp) else Modifier,
                    )
                }
            }
        }

        // Pílulas inferiores (meteorologia à esquerda e música à direita) com intervalo mínimo garantido
        if (weatherLine != null || media != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = AMBIENT_HORIZONTAL_MARGIN_DP.dp,
                        end = AMBIENT_HORIZONTAL_MARGIN_DP.dp,
                        bottom = AMBIENT_BOTTOM_MARGIN_DP.dp,
                    ),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (weatherLine != null) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = pillMaxWidths.weatherMaxWidthDp.dp)
                            .background(surfaceColor, pillShape)
                            .border(1.dp, borderColor, pillShape)
                            .padding(horizontal = 20.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isNothingDot) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(8.dp)
                                    .background(Color(style.nothingDotColorArgb), CircleShape),
                            )
                            WeatherConditionIcon(
                                condition = model.weatherCondition,
                                isNight = model.weatherIsNight,
                                tint = primaryTextColor,
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(18.dp),
                            )
                        } else if (scheme.profile.isMaterial || scheme.profile.isGlass) {
                            WeatherConditionIcon(
                                condition = model.weatherCondition,
                                isNight = model.weatherIsNight,
                                tint = scheme.primary,
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(18.dp),
                            )
                        }
                        Text(
                            text = weatherLine,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = weatherFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 16.sp,
                            ),
                            color = primaryTextColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = if (weatherLine != null && media != null) AMBIENT_PILL_MIN_GAP_DP.dp else 0.dp),
                )

                if (media != null) {
                    val mediaTitle = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                    val mediaSubtitle = if (media.artist.isNotBlank()) {
                        stringResource(R.string.now_playing_source_format, media.artist, media.appLabel)
                    } else {
                        media.appLabel
                    }
                    Row(
                        modifier = Modifier
                            .widthIn(max = pillMaxWidths.mediaMaxWidthDp.dp)
                            .background(surfaceColor, pillShape)
                            .border(1.dp, borderColor, pillShape)
                            .padding(start = 14.dp, top = 10.dp, end = 20.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(32.dp)
                                .background(Color(style.badgeBgColorArgb), badgeShape)
                                .border(1.dp, Color(style.badgeBorderColorArgb), badgeShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_music_note),
                                contentDescription = null,
                                tint = Color(style.badgeIconTintArgb),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            SmoothGpuMarqueeText(
                                text = mediaTitle,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = mediaTitleFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    lineHeight = 17.sp,
                                ),
                                color = primaryTextColor,
                                shouldMarquee = shouldRunMarquee,
                                scrollSecondsState = marqueeScrollSecondsState,
                            )
                            if (mediaSubtitle.isNotBlank()) {
                                SmoothGpuMarqueeText(
                                    text = mediaSubtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = mediaSubtitleFont,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 13.sp,
                                        lineHeight = 15.sp,
                                    ),
                                    color = secondaryTextColor,
                                    shouldMarquee = shouldRunMarquee,
                                    scrollSecondsState = marqueeScrollSecondsState,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
