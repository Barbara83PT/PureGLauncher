package io.pureg.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.core.wallpaper.WallpaperSpec
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.ui.glass.rememberAntiBandingNoiseBrush
import io.pureg.launcher.ui.theme.LocalMaterialPalette
import io.pureg.launcher.ui.theme.LocalNothingPalette
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens

/**
 * Camada de fundo modular alimentada por [WallpaperProvider].
 * Suporta os fundos estáticos leves em Compose ([StaticWallpaperStyle]), incluindo os padrões
 * técnicos Nothing (`NOTHING_DOT_GRID` e `NOTHING_TECH_GRID`) com simplificação automática em
 * `ULTRA_LIGHT`, mantendo compatibilidade total com boxes <= 2 GB RAM e `minSdk = 26`.
 */
@Composable
fun LauncherWallpaperLayer(
    spec: WallpaperSpec,
    modifier: Modifier = Modifier,
    staticStyle: StaticWallpaperStyle = StaticWallpaperStyle.SYSTEM_THEME,
    dayPeriod: DayPeriod = DayPeriod.NIGHT,
) {
    val performanceProfile = LocalPerformanceProfile.current
    val materialPalette = LocalMaterialPalette.current
    val nothingPalette = LocalNothingPalette.current
    val isMaterial = PureGTokens.activeTheme == MenuThemeMode.GOOGLE_TV
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val dotDensity = PureGTokens.activeNothingDotDensity
    val ultraLight = performanceProfile.ultraLightActive
    val isDay = dayPeriod == DayPeriod.DAY

    Box(modifier = modifier.fillMaxSize()) {
        when (spec) {
            is WallpaperSpec.StaticGradient -> {
                val noiseBrush = rememberAntiBandingNoiseBrush()
                val baseColor = when (staticStyle) {
                    StaticWallpaperStyle.SOLID_MINIMAL -> if (isDay) Color(0xFFFFFFFF) else Color(0xFF000000)
                    StaticWallpaperStyle.SLATE_GRADIENT -> if (isDay) Color(0xFFEDF1F8) else Color(0xFF0B111C)
                    StaticWallpaperStyle.PUREG_BRAND -> if (isDay) Color(0xFFF3F4FC) else Color(0xFF080A12)
                    StaticWallpaperStyle.NOTHING_DOT_GRID -> if (isNothing) {
                        nothingPalette.bgCanvas
                    } else if (isDay) {
                        Color(0xFFF2F2EE)
                    } else {
                        Color(0xFF000000)
                    }
                    StaticWallpaperStyle.NOTHING_TECH_GRID -> if (isNothing) {
                        nothingPalette.bgCanvas
                    } else if (isDay) {
                        Color(0xFFE8ECEF)
                    } else {
                        Color(0xFF0A0C10)
                    }
                    StaticWallpaperStyle.SYSTEM_THEME -> PureGColors.Background
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseColor)
                        .drawBehind {
                            when (staticStyle) {
                                StaticWallpaperStyle.SOLID_MINIMAL -> Unit

                                StaticWallpaperStyle.SLATE_GRADIENT -> {
                                    val topCol = if (isDay) Color(0xFFE3EAF6) else Color(0xFF172338)
                                    val botCol = if (isDay) Color(0xFFF8FAFE) else Color(0xFF090D15)
                                    drawRect(
                                        brush = Brush.verticalGradient(colors = listOf(topCol, botCol)),
                                    )
                                }

                                StaticWallpaperStyle.PUREG_BRAND -> {
                                    val alphaScale = if (isDay) 0.14f else 0.24f
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                PureGTokens.BrandBlue.copy(alpha = alphaScale),
                                                Color.Transparent,
                                            ),
                                            center = Offset(size.width * 0.16f, size.height * 0.14f),
                                            radius = maxOf(size.width, size.height) * 0.58f,
                                        ),
                                    )
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                PureGTokens.BrandPink.copy(alpha = alphaScale * 0.78f),
                                                Color.Transparent,
                                            ),
                                            center = Offset(size.width * 0.84f, size.height * 0.22f),
                                            radius = maxOf(size.width, size.height) * 0.52f,
                                        ),
                                    )
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                PureGTokens.BrandCyan.copy(alpha = alphaScale * 0.65f),
                                                Color.Transparent,
                                            ),
                                            center = Offset(size.width * 0.54f, size.height * 0.94f),
                                            radius = maxOf(size.width, size.height) * 0.55f,
                                        ),
                                    )
                                }

                                StaticWallpaperStyle.NOTHING_DOT_GRID -> if (!ultraLight) {
                                    val dotColor = if (isNothing) {
                                        nothingPalette.patternColor.copy(
                                            alpha = (nothingPalette.patternColor.alpha * dotDensity.alphaMultiplier).coerceIn(0.03f, 0.22f),
                                        )
                                    } else if (isDay) {
                                        Color(0x1A0A0A0C)
                                    } else {
                                        Color(0x17FFFFFF)
                                    }
                                    drawNothingDotMatrixPattern(
                                        color = dotColor,
                                        spacingPx = dotDensity.spacingDp.dp.toPx(),
                                        strokeWidthPx = (dotDensity.dotRadiusDp * 2f).dp.toPx(),
                                    )
                                }

                                StaticWallpaperStyle.NOTHING_TECH_GRID -> if (!ultraLight) {
                                    val gridColor = if (isNothing) {
                                        nothingPalette.patternColor
                                    } else if (isDay) {
                                        Color(0x0C0F172A)
                                    } else {
                                        Color(0x09FFFFFF)
                                    }
                                    val gridStepDp = when (dotDensity) {
                                        NothingDotDensity.FINE -> 40.dp
                                        NothingDotDensity.BALANCED -> 52.dp
                                        NothingDotDensity.COMPACT -> 28.dp
                                    }
                                    drawNothingTechnicalGridPattern(
                                        color = gridColor,
                                        stepPx = gridStepDp.toPx(),
                                        strokeWidthPx = 1.dp.toPx(),
                                    )
                                }

                                StaticWallpaperStyle.SYSTEM_THEME -> {
                                    if (isMaterial) {
                                        if (materialPalette.bgMesh1.alpha > 0f) {
                                            drawRect(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(materialPalette.bgMesh1, Color.Transparent),
                                                    center = Offset(size.width * 0.14f, size.height * 0.12f),
                                                    radius = size.width * 0.52f,
                                                ),
                                            )
                                        }
                                        if (materialPalette.bgMesh2.alpha > 0f) {
                                            drawRect(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(materialPalette.bgMesh2, Color.Transparent),
                                                    center = Offset(size.width * 0.86f, size.height * 0.18f),
                                                    radius = size.width * 0.48f,
                                                ),
                                            )
                                        }
                                        if (materialPalette.bgMesh3.alpha > 0f) {
                                            drawRect(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(materialPalette.bgMesh3, Color.Transparent),
                                                    center = Offset(size.width * 0.56f, size.height * 0.96f),
                                                    radius = size.width * 0.56f,
                                                ),
                                            )
                                        }
                                    } else if (isNothing) {
                                        if (!ultraLight) {
                                            if (nothingPalette.useTechnicalGridPattern) {
                                                val gridStepDp = when (dotDensity) {
                                                    NothingDotDensity.FINE -> 40.dp
                                                    NothingDotDensity.BALANCED -> 52.dp
                                                    NothingDotDensity.COMPACT -> 28.dp
                                                }
                                                drawNothingTechnicalGridPattern(
                                                    color = nothingPalette.patternColor,
                                                    stepPx = gridStepDp.toPx(),
                                                    strokeWidthPx = 1.dp.toPx(),
                                                )
                                            } else {
                                                val dotColor = nothingPalette.patternColor.copy(
                                                    alpha = (nothingPalette.patternColor.alpha * dotDensity.alphaMultiplier)
                                                        .coerceIn(0.03f, 0.22f),
                                                )
                                                drawNothingDotMatrixPattern(
                                                    color = dotColor,
                                                    spacingPx = dotDensity.spacingDp.dp.toPx(),
                                                    strokeWidthPx = (dotDensity.dotRadiusDp * 2f).dp.toPx(),
                                                )
                                            }
                                        }
                                    } else {
                                        val radialBrush = Brush.radialGradient(
                                            colors = listOf(
                                                PureGColors.RadialGlow.copy(alpha = 0.32f),
                                                Color.Transparent,
                                            ),
                                            center = Offset(size.width / 2f, 0f),
                                            radius = maxOf(size.width, size.height) * 0.85f,
                                        )
                                        drawRect(brush = radialBrush)
                                    }
                                }
                            }
                            if (noiseBrush != null && staticStyle != StaticWallpaperStyle.SOLID_MINIMAL) {
                                drawRect(brush = noiseBrush)
                            }
                        },
                )
            }

            is WallpaperSpec.StaticDrawable -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(spec.fallbackColorArgb)),
                )
                Image(
                    painter = painterResource(id = spec.drawableResId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PureGColors.Scrim),
                )
            }

            is WallpaperSpec.DynamicUri -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(spec.fallbackColorArgb)),
                )
                val context = LocalContext.current
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(spec.uri)
                        .size(
                            performanceProfile.maxWallpaperWidthPx,
                            performanceProfile.maxWallpaperHeightPx,
                        )
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PureGColors.Scrim),
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNothingDotMatrixPattern(
    color: Color,
    spacingPx: Float,
    strokeWidthPx: Float,
) {
    val step = spacingPx.coerceAtLeast(8f)
    val points = ArrayList<Offset>(((size.width / step).toInt() + 1) * ((size.height / step).toInt() + 1))
    var y = step * 0.5f
    while (y < size.height) {
        var x = step * 0.5f
        while (x < size.width) {
            points.add(Offset(x, y))
            x += step
        }
        y += step
    }
    if (points.isNotEmpty()) {
        drawPoints(
            points = points,
            pointMode = PointMode.Points,
            color = color,
            strokeWidth = strokeWidthPx,
            cap = StrokeCap.Round,
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNothingTechnicalGridPattern(
    color: Color,
    stepPx: Float,
    strokeWidthPx: Float,
) {
    val step = stepPx.coerceAtLeast(16f)
    var x = step
    while (x < size.width) {
        drawLine(
            color = color,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = strokeWidthPx,
        )
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = strokeWidthPx,
        )
        y += step
    }
}
