package io.pureg.launcher.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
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
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.resolveDreamCapsuleSurface
import io.pureg.launcher.ui.theme.resolveLiquidGlassPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Protetor de ecrã / ecrã de bloqueio interno (Ideia 5 — Placa Central Ambient).
 * Mantém o wallpaper a 100% de brilho, texto 100% branco e adapta placas, bordas e tipografia
 * automaticamente aos 3 temas da PureG Launcher (Google TV, Liquid Glass e Nothing OS).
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
    val themeMode = PureGTokens.activeTheme

    var currentTime by remember { mutableStateOf(Instant.now().atZone(ZoneId.systemDefault())) }
    var burnInCycle by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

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
        1 -> 10.dp
        2 -> (-10).dp
        else -> 6.dp
    }
    val targetOffsetY = when (burnInCycle) {
        0 -> 0.dp
        1 -> (-6).dp
        2 -> 6.dp
        else -> 8.dp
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
        currentTime.format(DateTimeFormatter.ofPattern("EEEE · d MMMM", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
            .uppercase(locale)
    }

    val plaqueShape: Shape = when (themeMode) {
        MenuThemeMode.GOOGLE_TV -> RoundedCornerShape(28.dp)
        MenuThemeMode.LIQUID_GLASS -> RoundedCornerShape(32.dp)
        MenuThemeMode.NOTHING_OS -> RoundedCornerShape(14.dp)
    }
    val pillShape: Shape = when (themeMode) {
        MenuThemeMode.NOTHING_OS -> RoundedCornerShape(10.dp)
        else -> RoundedCornerShape(999.dp)
    }
    // Cápsula do Liquid Glass resolvida pela mesma política pura do DreamService real:
    // vidro branco leitoso em Modo Dia (texto antracite), vidro fumado à noite (texto branco).
    val glassPalette = resolveLiquidGlassPalette(
        PureGTokens.activeGlassVariant,
        PureGTokens.activeGlassDayPeriod,
    )
    val surfaceColor = if (themeMode == MenuThemeMode.LIQUID_GLASS) {
        resolveDreamCapsuleSurface(glassPalette)
    } else {
        PureGTokens.HudSurface
    }
    val borderColor = PureGTokens.HudBorder
    val fontFamily = if (themeMode == MenuThemeMode.NOTHING_OS) FontFamily.Monospace else FontFamily.SansSerif
    val isGlass = themeMode == MenuThemeMode.LIQUID_GLASS
    // No Liquid Glass a cápsula segue a paleta Dia/Noite: em Modo Dia o vidro é claro e o
    // conteúdo antracite de alto contraste; de noite o vidro é fumado com conteúdo branco.
    // Nos restantes temas mantém o branco original.
    val contentColor = if (isGlass) PureGTokens.OnSurface else Color.White
    val contentSecondaryColor = if (isGlass) PureGTokens.OnSurfaceSecondary else Color.White.copy(alpha = 0.92f)
    // Em Modo Dia a cápsula é clara: a sombra do texto tem de ser um halo branco suave e NÃO
    // a sombra escura herdada do layout XML (que criava um borrão sujo a branco sobre branco).
    val clockTextShadow = PureGTokens.TextShadow
    val isDayGlass = isGlass && PureGTokens.activeGlassDayPeriod == DayPeriod.DAY

    val overlayContent: @Composable () -> Unit = {
        Box(
            modifier = modifier
                .fillMaxSize()
                .then(
                    if (transparentBackground) {
                        Modifier
                    } else {
                        Modifier.background(Color(0xFF090C11))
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
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Placa Central Ambient (Hora + Data em branco)
            if (config.showClock || config.showWeekday) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp)
                        .offset(x = animatedOffsetX, y = animatedOffsetY)
                        .clip(plaqueShape)
                        .then(
                            if (isGlass) {
                                Modifier.background(
                                    Brush.verticalGradient(
                                        listOf(
                                            if (isDayGlass) {
                                                Color.White.copy(alpha = 0.55f)
                                            } else {
                                                Color.White.copy(alpha = 0.16f)
                                            },
                                            surfaceColor,
                                        ),
                                    ),
                                )
                            } else {
                                Modifier.background(surfaceColor)
                            },
                        )
                        .border(BorderStroke(1.dp, borderColor), plaqueShape)
                        .padding(horizontal = 42.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (config.showClock) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = fontFamily,
                                fontWeight = if (themeMode == MenuThemeMode.NOTHING_OS) FontWeight.Normal else FontWeight.Light,
                                fontSize = 76.sp,
                                letterSpacing = if (themeMode == MenuThemeMode.NOTHING_OS) 3.sp else 1.sp,
                                shadow = clockTextShadow,
                            ),
                            color = contentColor,
                        )
                    }

                    if (config.showWeekday) {
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = if (themeMode == MenuThemeMode.NOTHING_OS) 14.sp else 16.sp,
                                letterSpacing = if (themeMode == MenuThemeMode.NOTHING_OS) 2.sp else 0.8.sp,
                                shadow = clockTextShadow,
                            ),
                            color = contentSecondaryColor,
                        )
                    }
                }
            }

            // Micro-pílula inferior esquerda: Meteorologia (ancorada à base, imóvel)
            if (config.showWeather) {
                val temp = weatherState.temperatureCelsius
                if (weatherState.isConfigured && temp != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 48.dp, bottom = 40.dp)
                            .offset(x = animatedOffsetX * 0.5f)
                            .clip(pillShape)
                            .background(surfaceColor)
                            .border(BorderStroke(1.dp, borderColor), pillShape)
                            .padding(horizontal = 20.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (themeMode == MenuThemeMode.NOTHING_OS) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(PureGTokens.BrandPink, CircleShape),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_weather),
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.weather_temp_format,
                                temp,
                                stringResource(weatherState.conditionLabelRes()),
                                weatherState.cityName,
                            ),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                            ),
                            color = contentColor,
                        )
                    }
                }
            }

            // Micro-pílula inferior direita: A Tocar Agora (ancorada independentemente à base)
            if (config.showNowPlaying && nowPlaying != null) {
                ScreensaverNowPlayingPill(
                    nowPlaying = nowPlaying,
                    themeMode = themeMode,
                    pillShape = pillShape,
                    surfaceColor = surfaceColor,
                    borderColor = borderColor,
                    contentColor = contentColor,
                    contentSecondaryColor = contentSecondaryColor,
                    fontFamily = fontFamily,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 48.dp, bottom = 40.dp)
                        .offset(x = -animatedOffsetX * 0.5f)
                        .widthIn(max = 420.dp),
                )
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
private fun ScreensaverNowPlayingPill(
    nowPlaying: NowPlayingState,
    themeMode: MenuThemeMode,
    pillShape: Shape,
    surfaceColor: Color,
    borderColor: Color,
    contentColor: Color,
    contentSecondaryColor: Color,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
) {
    val badgeShape: Shape = if (themeMode == MenuThemeMode.NOTHING_OS) RoundedCornerShape(8.dp) else CircleShape

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(surfaceColor)
            .border(BorderStroke(1.dp, borderColor), pillShape)
            .padding(start = 14.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val artwork: Any? = nowPlaying.artworkBitmap ?: nowPlaying.artworkUri
        if (artwork != null) {
            AsyncImage(
                model = artwork,
                contentDescription = null,
                modifier = Modifier
                    .size(34.dp)
                    .clip(badgeShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(PureGTokens.IconBadgeContainer, badgeShape)
                    .border(BorderStroke(1.dp, PureGTokens.IconBadgeBorder), badgeShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = nowPlaying.title.ifBlank { stringResource(R.string.home_now_playing_title) },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                ),
                color = contentColor,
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
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                    ),
                    color = contentSecondaryColor.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
