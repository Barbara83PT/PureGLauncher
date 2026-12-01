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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.wallpaper.WallpaperSpec
import io.pureg.launcher.ui.glass.rememberAntiBandingNoiseBrush
import io.pureg.launcher.ui.theme.PureGColors

/**
 * Camada de fundo modular alimentada por [WallpaperProvider].
 * Fundo global leve (<= 2 GB RAM, SEM RenderEffect blur):
 * Fundo base #090C12 com um único Brush.radialGradient estático e subtil no topo (#182438 a ~32% opacidade -> transparente).
 */
@Composable
fun LauncherWallpaperLayer(
    spec: WallpaperSpec,
    modifier: Modifier = Modifier,
) {
    val performanceProfile = LocalPerformanceProfile.current

    Box(modifier = modifier.fillMaxSize()) {
        when (spec) {
            is WallpaperSpec.StaticGradient -> {
                val noiseBrush = rememberAntiBandingNoiseBrush()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PureGColors.Background)
                        .drawBehind {
                            val radialBrush = Brush.radialGradient(
                                colors = listOf(
                                    PureGColors.RadialGlow.copy(alpha = 0.32f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width / 2f, 0f),
                                radius = maxOf(size.width, size.height) * 0.85f,
                            )
                            drawRect(brush = radialBrush)
                            if (noiseBrush != null) {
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
