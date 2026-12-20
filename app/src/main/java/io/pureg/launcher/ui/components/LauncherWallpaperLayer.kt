package io.pureg.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.core.wallpaper.WallpaperSpec
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.ui.glass.rememberAntiBandingNoiseBrush
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Camada de fundo modular alimentada por [WallpaperSpec].
 * No modo estático usa os fundos temáticos do Fundo Estático Base ([StaticWallpaperStyle])
 * em variante Dia/Noite; nos restantes specs mantém o comportamento anterior.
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
    val isDay = dayPeriod == DayPeriod.DAY

    Box(modifier = modifier.fillMaxSize()) {
        when (spec) {
            is WallpaperSpec.StaticGradient -> {
                val noiseBrush = rememberAntiBandingNoiseBrush()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scheme.surface),
                ) {
                    Image(
                        painter = painterResource(id = staticStyle.backgroundRes(isDay)),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (noiseBrush != null && staticStyle != StaticWallpaperStyle.SOLID_MINIMAL) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithCache {
                                    onDrawBehind {
                                        drawRect(brush = noiseBrush)
                                    }
                                },
                        )
                    }
                }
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
