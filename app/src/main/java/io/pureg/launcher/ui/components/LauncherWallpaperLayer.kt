package io.pureg.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
import io.pureg.launcher.ui.theme.LocalPureGThemeMode
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.NothingDotDensity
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
    val scheme = LocalPureGVisualScheme.current
    val materialPalette = LocalMaterialPalette.current
    val nothingPalette = LocalNothingPalette.current
    val isMaterial = scheme.profile.isMaterial
    val isNothing = scheme.profile.isNothing
    val dotDensity = LocalPureGThemeMode.current.nothingDotDensity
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
                    } else {
                        scheme.surface
                    }
                    StaticWallpaperStyle.NOTHING_TECH_GRID -> if (isNothing) {
                        nothingPalette.bgCanvas
                    } else {
                        scheme.surfaceContainerLow
                    }
                    StaticWallpaperStyle.GLASS_ALPINE_LAKE -> if (isDay) {
                        Color(0xFF2B6CB0)
                    } else {
                        Color(0xFF040814)
                    }
                    StaticWallpaperStyle.GLASS_ATMOSPHERIC -> if (isDay) {
                        Color(0xFFD6E6FA)
                    } else {
                        Color(0xFF070B14)
                    }
                    StaticWallpaperStyle.SYSTEM_THEME -> scheme.surface
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseColor)
                        .drawWithCache {
                            val drawAction: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = when (staticStyle) {
                                StaticWallpaperStyle.SOLID_MINIMAL -> { {} }

                                StaticWallpaperStyle.SLATE_GRADIENT -> {
                                    val topCol = if (isDay) Color(0xFFE3EAF6) else Color(0xFF172338)
                                    val botCol = if (isDay) Color(0xFFF8FAFE) else Color(0xFF090D15)
                                    val slateBrush = Brush.verticalGradient(colors = listOf(topCol, botCol))
                                    ({ drawRect(brush = slateBrush) })
                                }

                                StaticWallpaperStyle.PUREG_BRAND -> {
                                    val alphaScale = if (isDay) 0.14f else 0.24f
                                    val b1 = Brush.radialGradient(
                                        colors = listOf(PureGTokens.BrandBlue.copy(alpha = alphaScale), Color.Transparent),
                                        center = Offset(size.width * 0.16f, size.height * 0.14f),
                                        radius = maxOf(size.width, size.height) * 0.58f,
                                    )
                                    val b2 = Brush.radialGradient(
                                        colors = listOf(PureGTokens.BrandPink.copy(alpha = alphaScale * 0.78f), Color.Transparent),
                                        center = Offset(size.width * 0.84f, size.height * 0.22f),
                                        radius = maxOf(size.width, size.height) * 0.52f,
                                    )
                                    val b3 = Brush.radialGradient(
                                        colors = listOf(PureGTokens.BrandCyan.copy(alpha = alphaScale * 0.65f), Color.Transparent),
                                        center = Offset(size.width * 0.54f, size.height * 0.94f),
                                        radius = maxOf(size.width, size.height) * 0.55f,
                                    )
                                    ({
                                        drawRect(brush = b1)
                                        drawRect(brush = b2)
                                        drawRect(brush = b3)
                                    })
                                }

                                StaticWallpaperStyle.NOTHING_DOT_GRID -> if (!ultraLight) {
                                    val dotColor = if (isNothing) {
                                        nothingPalette.patternColor.copy(
                                            alpha = (nothingPalette.patternColor.alpha * dotDensity.alphaMultiplier).coerceIn(0.03f, 0.22f),
                                        )
                                    } else {
                                        scheme.onSurface.copy(alpha = if (isDay) 0.10f else 0.09f)
                                    }
                                    val points = buildNothingDotMatrixPoints(
                                        width = size.width,
                                        height = size.height,
                                        spacingPx = dotDensity.spacingDp.dp.toPx(),
                                    )
                                    val strokeWidthPx = (dotDensity.dotRadiusDp * 2f).dp.toPx()
                                    ({
                                        if (points.isNotEmpty()) {
                                            drawPoints(
                                                points = points,
                                                pointMode = PointMode.Points,
                                                color = dotColor,
                                                strokeWidth = strokeWidthPx,
                                                cap = StrokeCap.Round,
                                            )
                                        }
                                    })
                                } else {
                                    {}
                                }

                                StaticWallpaperStyle.NOTHING_TECH_GRID -> if (!ultraLight) {
                                    val gridColor = if (isNothing) {
                                        nothingPalette.patternColor
                                    } else {
                                        scheme.onSurface.copy(alpha = if (isDay) 0.05f else 0.04f)
                                    }
                                    val gridStepDp = when (dotDensity) {
                                        NothingDotDensity.FINE -> 40.dp
                                        NothingDotDensity.BALANCED -> 52.dp
                                        NothingDotDensity.COMPACT -> 28.dp
                                    }
                                    val stepPx = gridStepDp.toPx()
                                    val strokeWidthPx = 1.dp.toPx()
                                    ({
                                        drawNothingTechnicalGridPattern(
                                            color = gridColor,
                                            stepPx = stepPx,
                                            strokeWidthPx = strokeWidthPx,
                                        )
                                    })
                                } else {
                                    {}
                                }

                                StaticWallpaperStyle.GLASS_ALPINE_LAKE -> {
                                    val skyColors = if (isDay) {
                                        listOf(
                                            Color(0xFF2B6CB0),
                                            Color(0xFF5CA4D8),
                                            Color(0xFFB6DAF2),
                                            Color(0xFF1D4263),
                                        )
                                    } else {
                                        listOf(
                                            Color(0xFF040814),
                                            Color(0xFF0D1B38),
                                            Color(0xFF1A2D54),
                                            Color(0xFF070F1E),
                                        )
                                    }
                                    val skyBrush = Brush.verticalGradient(colors = skyColors)
                                    if (!ultraLight) {
                                        val orbX = size.width * 0.74f
                                        val orbY = size.height * 0.21f
                                        val orbRadius = size.minDimension * 0.34f
                                        val orbColor = if (isDay) Color(0x99FFF8DC) else Color(0x66DCEBFF)
                                        val orbBrush = Brush.radialGradient(
                                            colors = listOf(orbColor, Color.Transparent),
                                            center = Offset(orbX, orbY),
                                            radius = orbRadius,
                                        )
                                        val ridgeTop = size.height * 0.56f
                                        val ridgeColor = if (isDay) Color(0xFF2A4A5E) else Color(0xFF0B1629)
                                        val ridgeBrush = Brush.verticalGradient(
                                            colors = listOf(
                                                ridgeColor.copy(alpha = 0.45f),
                                                if (isDay) Color(0xFF122A42) else Color(0xFF040812),
                                            ),
                                            startY = ridgeTop,
                                            endY = size.height,
                                        )
                                        val ridgeSize = androidx.compose.ui.geometry.Size(size.width, size.height - ridgeTop)
                                        ({
                                            drawRect(brush = skyBrush)
                                            drawCircle(brush = orbBrush, center = Offset(orbX, orbY), radius = orbRadius)
                                            drawRect(brush = ridgeBrush, topLeft = Offset(0f, ridgeTop), size = ridgeSize)
                                        })
                                    } else {
                                        ({ drawRect(brush = skyBrush) })
                                    }
                                }

                                StaticWallpaperStyle.GLASS_ATMOSPHERIC -> {
                                    val baseStops = if (isDay) {
                                        listOf(Color(0xFFD8E7FB), Color(0xFFAAC6EC), Color(0xFF6B93CC))
                                    } else {
                                        listOf(Color(0xFF070B14), Color(0xFF152442), Color(0xFF0A0D16))
                                    }
                                    val baseBrush = Brush.verticalGradient(colors = baseStops)
                                    if (!ultraLight) {
                                        val glowAlpha = if (isDay) 0.20f else 0.28f
                                        val g1 = Brush.radialGradient(
                                            colors = listOf(PureGTokens.BrandCyan.copy(alpha = glowAlpha), Color.Transparent),
                                            center = Offset(size.width * 0.78f, size.height * 0.28f),
                                            radius = size.maxDimension * 0.46f,
                                        )
                                        val g2 = Brush.radialGradient(
                                            colors = listOf(PureGTokens.BrandPurple.copy(alpha = glowAlpha * 0.85f), Color.Transparent),
                                            center = Offset(size.width * 0.28f, size.height * 0.74f),
                                            radius = size.maxDimension * 0.52f,
                                        )
                                        ({
                                            drawRect(brush = baseBrush)
                                            drawRect(brush = g1)
                                            drawRect(brush = g2)
                                        })
                                    } else {
                                        ({ drawRect(brush = baseBrush) })
                                    }
                                }

                                StaticWallpaperStyle.SYSTEM_THEME -> {
                                    if (isMaterial) {
                                        val b1 = if (materialPalette.bgMesh1.alpha > 0f) {
                                            Brush.radialGradient(
                                                colors = listOf(materialPalette.bgMesh1, Color.Transparent),
                                                center = Offset(size.width * 0.14f, size.height * 0.12f),
                                                radius = size.width * 0.52f,
                                            )
                                        } else null
                                        val b2 = if (materialPalette.bgMesh2.alpha > 0f) {
                                            Brush.radialGradient(
                                                colors = listOf(materialPalette.bgMesh2, Color.Transparent),
                                                center = Offset(size.width * 0.86f, size.height * 0.18f),
                                                radius = size.width * 0.48f,
                                            )
                                        } else null
                                        val b3 = if (materialPalette.bgMesh3.alpha > 0f) {
                                            Brush.radialGradient(
                                                colors = listOf(materialPalette.bgMesh3, Color.Transparent),
                                                center = Offset(size.width * 0.56f, size.height * 0.96f),
                                                radius = size.width * 0.56f,
                                            )
                                        } else null
                                        ({
                                            if (b1 != null) drawRect(brush = b1)
                                            if (b2 != null) drawRect(brush = b2)
                                            if (b3 != null) drawRect(brush = b3)
                                        })
                                    } else if (isNothing) {
                                        if (!ultraLight) {
                                            if (nothingPalette.useTechnicalGridPattern) {
                                                val gridStepDp = when (dotDensity) {
                                                    NothingDotDensity.FINE -> 40.dp
                                                    NothingDotDensity.BALANCED -> 52.dp
                                                    NothingDotDensity.COMPACT -> 28.dp
                                                }
                                                val stepPx = gridStepDp.toPx()
                                                val strokeWidthPx = 1.dp.toPx()
                                                val color = nothingPalette.patternColor
                                                ({
                                                    drawNothingTechnicalGridPattern(
                                                        color = color,
                                                        stepPx = stepPx,
                                                        strokeWidthPx = strokeWidthPx,
                                                    )
                                                })
                                            } else {
                                                val dotColor = nothingPalette.patternColor.copy(
                                                    alpha = (nothingPalette.patternColor.alpha * dotDensity.alphaMultiplier)
                                                        .coerceIn(0.03f, 0.22f),
                                                )
                                                val points = buildNothingDotMatrixPoints(
                                                    width = size.width,
                                                    height = size.height,
                                                    spacingPx = dotDensity.spacingDp.dp.toPx(),
                                                )
                                                val strokeWidthPx = (dotDensity.dotRadiusDp * 2f).dp.toPx()
                                                ({
                                                    if (points.isNotEmpty()) {
                                                        drawPoints(
                                                            points = points,
                                                            pointMode = PointMode.Points,
                                                            color = dotColor,
                                                            strokeWidth = strokeWidthPx,
                                                            cap = StrokeCap.Round,
                                                        )
                                                    }
                                                })
                                            }
                                        } else {
                                            {}
                                        }
                                    } else {
                                        val radialBrush = Brush.radialGradient(
                                            colors = listOf(scheme.radialGlow.copy(alpha = 0.32f), Color.Transparent),
                                            center = Offset(size.width / 2f, 0f),
                                            radius = maxOf(size.width, size.height) * 0.85f,
                                        )
                                        ({ drawRect(brush = radialBrush) })
                                    }
                                }
                            }
                            onDrawBehind {
                                drawAction()
                                if (noiseBrush != null && staticStyle != StaticWallpaperStyle.SOLID_MINIMAL) {
                                    drawRect(brush = noiseBrush)
                                }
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
                        .background(scheme.scrim),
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
                        .background(scheme.scrim),
                )
            }
        }
    }
}

private fun buildNothingDotMatrixPoints(
    width: Float,
    height: Float,
    spacingPx: Float,
): List<Offset> {
    val step = spacingPx.coerceAtLeast(8f)
    val points = ArrayList<Offset>(((width / step).toInt() + 1) * ((height / step).toInt() + 1))
    var y = step * 0.5f
    while (y < height) {
        var x = step * 0.5f
        while (x < width) {
            points.add(Offset(x, y))
            x += step
        }
        y += step
    }
    return points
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
