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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import io.pureg.launcher.feature.weather.MoonPhaseCalculator
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGVisualScheme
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
    val weatherConditionOnly: String? = null,
    val weatherConditionLabel: String? = null,
    val weatherCityOnly: String? = null,
    val weatherCityText: String?,
    val astroSummary: String? = null,
    val weatherCondition: WeatherCondition = WeatherCondition.CLEAR,
    val weatherIsNight: Boolean = false,
    val showClock: Boolean,
    val showWeekday: Boolean,
    val nowPlaying: NowPlayingState?,
) {
    val hasHud: Boolean
        get() = showClock || showWeekday || weatherFullLine != null
}

internal fun formatGlassAmbientWeatherSubtitle(
    conditionLabel: String?,
    cityLabel: String?,
): String = listOfNotNull(
    conditionLabel?.trim()?.takeIf { it.isNotEmpty() },
    cityLabel?.trim()?.takeIf { it.isNotEmpty() },
).joinToString(" · ")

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
        profile.isNothing && scheme.isDay -> 0x33111114
        profile.isNothing -> 0xFF3E3E48.toInt()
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
    val tempText = if (hasWeather) "$tempValue°C" else null
    val conditionLabel = if (hasWeather) stringResource(weatherState.conditionLabelRes()) else null
    val cityLabel = weatherState.cityName.takeIf { hasWeather && it.isNotBlank() }
    val weatherFullLine = if (hasWeather && conditionLabel != null) {
        if (cityLabel != null) {
            stringResource(R.string.weather_temp_format, tempValue ?: 0, conditionLabel, cityLabel)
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
    val weatherConditionOnly = if (hasWeather && conditionLabel != null) {
        "$tempValue°C · $conditionLabel".trim()
    } else {
        null
    }
    val moonInfo = remember(currentTime.toEpochSecond() / 600L, weatherState.condition) {
        MoonPhaseCalculator.calculate(
            epochMillisUtc = currentTime.toInstant().toEpochMilli(),
            condition = weatherState.condition,
        )
    }
    val astroSummary = "${stringResource(moonInfo.phase.labelRes)} · ${moonInfo.illuminationPercent}%"
    val model = LockScreenRenderModel(
        timeText = timeText,
        shortDateText = shortDateText,
        fullDateText = fullDateText,
        dotDateText = dotDateText,
        monoDateText = monoDateText,
        temperatureText = tempText,
        weatherFullLine = weatherFullLine,
        weatherConditionOnly = weatherConditionOnly,
        weatherConditionLabel = conditionLabel,
        weatherCityOnly = cityLabel,
        weatherCityText = weatherCompactCity,
        astroSummary = astroSummary,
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

    val hostView = LocalView.current
    var consumedBackDown by remember { mutableStateOf(false) }
    var overlayHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        var attempt = 0
        while (attempt < 15 && !overlayHasFocus) {
            withFrameNanos { }
            if (!hostView.hasFocus()) {
                runCatching { hostView.requestFocus() }
            }
            runCatching { focusRequester.requestFocus() }
            delay(50L)
            attempt += 1
        }
    }
    androidx.activity.compose.BackHandler(enabled = !useDialog) {
        if (!consumedBackDown) {
            consumedBackDown = true
            onDismiss()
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
                .onPreviewKeyEvent { event ->
                    val keyCode = event.nativeKeyEvent.keyCode
                    when {
                        keyCode == KeyEvent.KEYCODE_BACK && event.type == KeyEventType.KeyDown -> {
                            if (event.nativeKeyEvent.repeatCount == 0 && !consumedBackDown) {
                                consumedBackDown = true
                                onDismiss()
                            }
                            true
                        }
                        keyCode == KeyEvent.KEYCODE_BACK && event.type == KeyEventType.KeyUp -> {
                            consumedBackDown = false
                            true
                        }
                        keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                            keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                            keyCode == KeyEvent.KEYCODE_VOLUME_MUTE -> false
                        else -> true
                    }
                }
                .onFocusChanged { overlayHasFocus = it.hasFocus }
                .focusRequester(focusRequester)
                .focusable()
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

        // Nothing (ideia2 · Instrumento de Sala): faixa horizontal técnica no topo (108.dp altura,
        // 48.dp H, 32.dp T, borda 1.dp, fundo mate sólido) com 3 compartimentos: HORA | DATA & ASTRO | METEO
        // + micro-tira inferior de áudio apenas quando há reprodução, paridade 1:1 com PureGDreamService.
        if (isNothingDot) {
            val barShape = RoundedCornerShape(12.dp)
            if (model.showClock || model.showWeekday || weatherLine != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(start = 48.dp, end = 48.dp, top = 32.dp)
                        .height(108.dp)
                        .background(surfaceColor, barShape)
                        .border(1.dp, borderColor, barShape)
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (model.showClock) {
                        Column(
                            modifier = Modifier.weight(1.15f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(Color(style.nothingDotColorArgb), CircleShape),
                                )
                                Text(
                                    text = "01 ${stringResource(R.string.screensaver_toggle_clock).uppercase()} // TNUM",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = weekdayFont,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.6.sp,
                                    ),
                                    color = secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = model.timeText,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 64.sp,
                                    lineHeight = 66.sp,
                                    letterSpacing = 0.sp,
                                ),
                                color = primaryTextColor,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    if (model.showWeekday) {
                        if (model.showClock) {
                            Box(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 68.dp)
                                    .background(borderColor),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "02 ${stringResource(R.string.screensaver_toggle_weekday).uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = weekdayFont,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = secondaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = model.fullDateText.uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = mediaTitleFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    letterSpacing = 0.4.sp,
                                ),
                                color = primaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!model.astroSummary.isNullOrBlank()) {
                                Text(
                                    text = model.astroSummary.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = weekdayFont,
                                        fontSize = 12.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (weatherLine != null) {
                        if (model.showClock || model.showWeekday) {
                            Box(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 68.dp)
                                    .background(borderColor),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "03 ${stringResource(R.string.screensaver_toggle_weather).uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = weatherFont,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = secondaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WeatherConditionIcon(
                                    condition = model.weatherCondition,
                                    isNight = model.weatherIsNight,
                                    tint = primaryTextColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = (model.weatherConditionOnly ?: weatherLine).uppercase(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = mediaTitleFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = primaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!model.weatherCityOnly.isNullOrBlank()) {
                                Text(
                                    text = model.weatherCityOnly.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = weatherFont,
                                        fontSize = 12.sp,
                                    ),
                                    color = secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (media != null) {
                val mediaTitle = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                val stripText = if (media.artist.isNotBlank()) {
                    "${stringResource(R.string.home_now_playing_title).uppercase()} · ${mediaTitle.uppercase()} — ${media.artist.uppercase()}"
                } else {
                    "${stringResource(R.string.home_now_playing_title).uppercase()} · ${mediaTitle.uppercase()}"
                }
                val stripShape = RoundedCornerShape(8.dp)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = AMBIENT_HORIZONTAL_MARGIN_DP.dp, bottom = 36.dp)
                        .widthIn(max = 520.dp)
                        .background(surfaceColor, stripShape)
                        .border(1.dp, borderColor, stripShape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(Color(style.nothingDotColorArgb), CircleShape),
                    )
                    SmoothGpuMarqueeText(
                        text = stripText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = mediaSubtitleFont,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                        ),
                        color = primaryTextColor,
                        shouldMarquee = shouldRunMarquee,
                        scrollSecondsState = marqueeScrollSecondsState,
                    )
                }
            }
            return@BoxWithConstraints
        }

        // Glass (ideia1 · Cristal Flutuante — Dock Ambiente): unifica hora, data, meteorologia e
        // música numa única cápsula flutuante centrada na base (marginBottom 40.dp, height 96.dp,
        // radius 28.dp), com linha especular superior e divisórias verticais 1.dp — topo e centro
        // do céu 100% livres.
        if (scheme.profile.isGlass) {
            val dockShape = RoundedCornerShape(28.dp)
            val specularColor = if (scheme.isDay) Color(0xCCFFFFFF) else Color(0x3DFFFFFF)
            val weatherSubtitle = formatGlassAmbientWeatherSubtitle(
                conditionLabel = model.weatherConditionLabel,
                cityLabel = model.weatherCityOnly,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = AMBIENT_HORIZONTAL_MARGIN_DP.dp,
                        end = AMBIENT_HORIZONTAL_MARGIN_DP.dp,
                        bottom = AMBIENT_BOTTOM_MARGIN_DP.dp,
                    )
                    .heightIn(min = 96.dp)
                    .background(surfaceColor, dockShape)
                    .border(1.dp, borderColor, dockShape),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .height(1.dp)
                        .background(specularColor),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .padding(horizontal = 28.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    if (model.showClock || model.showWeekday) {
                        Column(
                            modifier = Modifier.weight(1.05f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (model.showClock) {
                                Text(
                                    text = model.timeText,
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = clockFont,
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.Light,
                                        fontSize = 64.sp,
                                        lineHeight = 66.sp,
                                    ),
                                    color = primaryTextColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            if (model.showWeekday) {
                                Text(
                                    text = model.fullDateText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = weekdayFont,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                    ),
                                    color = secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (weatherLine != null) {
                        if (model.showClock || model.showWeekday) {
                            Box(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 54.dp)
                                    .background(borderColor),
                            )
                        }
                        Row(
                            modifier = Modifier.weight(0.95f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            WeatherConditionIcon(
                                condition = model.weatherCondition,
                                isNight = model.weatherIsNight,
                                tint = scheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (model.temperatureText != null) {
                                    Text(
                                        text = model.temperatureText,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = clockFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 26.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = primaryTextColor,
                                        maxLines = 1,
                                    )
                                }
                                if (weatherSubtitle.isNotBlank()) {
                                    Text(
                                        text = weatherSubtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = weatherFont,
                                            fontSize = 13.sp,
                                        ),
                                        color = secondaryTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    if (media != null) {
                        if (model.showClock || model.showWeekday || weatherLine != null) {
                            Box(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 54.dp)
                                    .background(borderColor),
                            )
                        }
                        val mediaTitle = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                        val mediaSubtitle = if (media.artist.isNotBlank()) {
                            stringResource(R.string.now_playing_source_format, media.artist, media.appLabel)
                        } else {
                            media.appLabel
                        }
                        Row(
                            modifier = Modifier.weight(1.1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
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
                                modifier = Modifier.weight(1f),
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
            return@BoxWithConstraints
        }

        // Material (ideia3 · Essencial Tonal Ultra-Limpa): relógio 88.sp leve no canto superior-esquerdo
        // sem placa opaca nem borda de caixa (halo radial suave atrás do texto), data e temperatura/condição
        // numa única linha, e micro-pílula de música em baixo-esquerda (44.dp altura, 999.dp raio).
        if (scheme.profile.isMaterial) {
            val radialScrimColor = if (scheme.isDay) {
                Color(0x94FFFFFF) // halo suave claro no canto superior esquerdo (zero borda retangular)
            } else {
                Color(0x6B131314) // halo suave escuro no canto superior esquerdo (zero borda retangular)
            }
            val materialClockInk = scheme.onSurface
            val materialMetaInk = scheme.onSurfaceVariant
            val materialWeatherCondition = model.weatherConditionOnly ?: model.temperatureText
            if (model.showClock || model.showWeekday || materialWeatherCondition != null) {
                // Camada larga de halo radial puro (sem clip/shape retangular!)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(radialScrimColor, Color.Transparent),
                                center = androidx.compose.ui.geometry.Offset(x = 320f, y = 180f),
                                radius = 780f,
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = AMBIENT_HORIZONTAL_MARGIN_DP.dp, top = 38.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (model.showClock) {
                        Text(
                            text = model.timeText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = clockFont,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Medium,
                                fontSize = 88.sp,
                                lineHeight = 90.sp,
                                letterSpacing = (-1).sp,
                            ),
                            color = materialClockInk,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    val metaInline = buildList {
                        if (model.showWeekday) add(model.shortDateText)
                        if (materialWeatherCondition != null) add(materialWeatherCondition)
                    }.joinToString(" · ")
                    if (metaInline.isNotBlank()) {
                        Text(
                            text = metaInline,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = weekdayFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 16.sp,
                            ),
                            color = materialMetaInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (media != null) {
                val mediaTitle = media.title.ifBlank { stringResource(R.string.home_now_playing_title) }
                val mediaLine = if (media.artist.isNotBlank()) "$mediaTitle — ${media.artist}" else mediaTitle
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = AMBIENT_HORIZONTAL_MARGIN_DP.dp, bottom = 36.dp)
                        .heightIn(min = 44.dp)
                        .widthIn(max = 520.dp)
                        .background(surfaceColor, pillShape)
                        .padding(start = 9.dp, top = 6.dp, end = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(Color(style.badgeBgColorArgb), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_music_note),
                            contentDescription = null,
                            tint = Color(style.badgeIconTintArgb),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    SmoothGpuMarqueeText(
                        text = mediaLine,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = mediaTitleFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                        ),
                        color = primaryTextColor,
                        shouldMarquee = shouldRunMarquee,
                        scrollSecondsState = marqueeScrollSecondsState,
                    )
                }
            }
            return@BoxWithConstraints
        }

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
