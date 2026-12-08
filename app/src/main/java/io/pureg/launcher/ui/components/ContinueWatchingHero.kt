package io.pureg.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import android.graphics.Bitmap
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import coil3.request.crossfade
import coil3.size.Size
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.watchnext.ContinueWatchingItem
import io.pureg.launcher.ui.glass.liquidGlassBackground
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults
import java.util.Locale

/**
 * Regras puras do Cinema Hero (testáveis em JVM sem Compose/Android).
 */
object ContinueWatchingHeroLogic {
    // Debounce curto (auditado em 180–220 ms): mantém o hero responsivo e evita
    // cadenas de descodagens durante rajadas rápidas de D-Pad no Continuar a Ver.
    const val FOCUS_DEBOUNCE_MS = 200L

    // Limite de descodagem do backdrop: nunca acima de 1080p, evitando bitmaps
    // gigantes (pressão de GC e jank) em TVs com ecrã 1920x1080.
    const val BACKDROP_MAX_WIDTH_PX = 1920
    const val BACKDROP_MAX_HEIGHT_PX = 1080

    fun shouldShowHeroBackdrop(
        heroEnabled: Boolean,
        ultraLightActive: Boolean,
        activeItem: ContinueWatchingItem?,
    ): Boolean {
        return heroEnabled && !ultraLightActive && activeItem != null
    }

    fun resolveBackdropUrl(
        heroEnabled: Boolean,
        ultraLightActive: Boolean,
        activeItem: ContinueWatchingItem?,
    ): String? {
        if (!shouldShowHeroBackdrop(heroEnabled, ultraLightActive, activeItem)) return null
        return activeItem?.preferredHeroBackdropUrl
    }

    /**
     * Tamanho explícito do pedido Coil do backdrop, limitado a 1080p.
     * Puro para ser testável em JVM.
     */
    fun backdropRequestSize(
        screenWidthPx: Int = BACKDROP_MAX_WIDTH_PX,
        screenHeightPx: Int = BACKDROP_MAX_HEIGHT_PX,
    ): Size {
        return Size(
            width = screenWidthPx.coerceAtMost(BACKDROP_MAX_WIDTH_PX),
            height = screenHeightPx.coerceAtMost(BACKDROP_MAX_HEIGHT_PX),
        )
    }
}

/**
 * Camada de fundo Cinema Hero com Crossfade suave e scrims WCAG à esquerda e na base.
 * Quando [backdropUrl] é `null`, permanece totalmente transparente para mostrar o wallpaper dinâmico.
 */
@Composable
fun ContinueWatchingHeroBackdrop(
    backdropUrl: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profile = LocalPerformanceProfile.current
    val preferRgb565 = profile.preferRgb565
    val backdropSize = remember(profile.maxWallpaperWidthPx, profile.maxWallpaperHeightPx, profile.isLowRamHardware) {
        if (profile.isLowRamHardware) {
            ContinueWatchingHeroLogic.backdropRequestSize(1280, 720)
        } else {
            ContinueWatchingHeroLogic.backdropRequestSize(
                profile.maxWallpaperWidthPx,
                profile.maxWallpaperHeightPx,
            )
        }
    }
    val leftScrimBrush = remember {
        Brush.horizontalGradient(
            0.0f to Color.Black.copy(alpha = 0.86f),
            0.45f to Color.Black.copy(alpha = 0.56f),
            1.0f to Color.Black.copy(alpha = 0.18f),
        )
    }
    val bottomScrimBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.55f to Color.Black.copy(alpha = 0.35f),
            1.0f to Color.Black.copy(alpha = 0.84f),
        )
    }
    // URL do backdrop anterior: usado como placeholderMemoryCacheKey para que o novo
    // pedido reutilize o frame anterior em cache e nunca fique preto durante o fade.
    var previousUrl by remember { mutableStateOf<String?>(null) }
    Crossfade(
        targetState = backdropUrl,
        animationSpec = tween(durationMillis = 220),
        modifier = modifier.fillMaxSize(),
        label = "continue_watching_hero_backdrop",
    ) { url ->
        if (!url.isNullOrBlank()) {
            val placeholderKey = remember(url, previousUrl) {
                previousUrl?.takeIf { it != url }?.let { MemoryCache.Key(it) }
            }
            val backdropRequest = remember(context, url, backdropSize, preferRgb565, placeholderKey) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(backdropSize)
                    .allowRgb565(preferRgb565)
                    .bitmapConfig(if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
                    .placeholderMemoryCacheKey(placeholderKey)
                    .crossfade(true)
                    .build()
            }
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = backdropRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Scrim escuro à esquerda para contraste WCAG do bloco Hero
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(leftScrimBrush),
                )
                // Scrim escuro na base para contraste da linha de cartões
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bottomScrimBrush),
                )
            }
        }
    }
    // Regista o URL atual APÓS a composição: no próximo backdrop ele entra como
    // placeholderMemoryCacheKey (frame anterior visível enquanto o novo carrega).
    LaunchedEffect(backdropUrl) {
        if (!backdropUrl.isNullOrBlank()) {
            previousUrl = backdropUrl
        }
    }
}

/**
 * Bloco informativo Cinema Hero à esquerda (logótipo/título, badges, progresso, géneros, sinopse e botão Reproduzir).
 */
@Composable
fun ContinueWatchingHeroInfoBlock(
    item: ContinueWatchingItem?,
    visible: Boolean,
    onPlayClick: (ContinueWatchingItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible && item != null,
        enter = fadeIn(animationSpec = tween(260)),
        exit = fadeOut(animationSpec = tween(200)),
        modifier = modifier,
    ) {
        val current = item ?: return@AnimatedVisibility
        val context = LocalContext.current

        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .padding(horizontal = 48.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!current.logoUrl.isNullOrBlank()) {
                val logoRequest = remember(context, current.logoUrl) {
                    ImageRequest.Builder(context)
                        .data(current.logoUrl)
                        .size(720, 136)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = logoRequest,
                    contentDescription = current.title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .heightIn(max = 68.dp)
                        .widthIn(max = 360.dp),
                )
            } else {
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        shadow = PureGTokens.TextShadow,
                    ),
                    color = PureGTokens.TextOnDarkScrim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!current.subtitle.isNullOrBlank()) {
                Text(
                    text = current.subtitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                        shadow = PureGTokens.TextShadow,
                    ),
                    color = PureGTokens.TextOnDarkScrim.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Badges compactos: ★ nota, ano, app de origem
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                current.rating?.let { rating ->
                    HeroMetaBadge(
                        text = String.format(Locale.US, "%.1f", rating),
                        leadingStar = true,
                    )
                }
                current.releaseYear?.let { year ->
                    HeroMetaBadge(text = year.toString())
                }
                if (current.appLabel.isNotBlank()) {
                    HeroMetaBadge(text = current.appLabel)
                }
                if (current.genres.isNotEmpty()) {
                    Text(
                        text = current.genres.take(3).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = PureGTokens.TextOnDarkScrim.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Barra de progresso
            current.progressPercent?.let { pct ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.home_continue_watching_progress, pct),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = PureGTokens.TextOnDarkScrim,
                    )
                    Box(
                        modifier = Modifier
                            .width(240.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.24f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((pct / 100f).coerceIn(0.02f, 1f))
                                .background(PureGColors.Primary),
                        )
                    }
                }
            }

            if (!current.overview.isNullOrBlank()) {
                Text(
                    text = current.overview,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        shadow = PureGTokens.TextShadow,
                    ),
                    color = PureGTokens.TextOnDarkScrim.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Botão Reproduzir estilizado com a paleta/tema ativo
            val playShape = RoundedCornerShape(
                if (PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS) 10.dp else 24.dp,
            )
            val buttonModifier = if (PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS) {
                Modifier.liquidGlassBackground(
                    shape = playShape,
                    isCircle = false,
                    fallbackColor = PureGColors.Primary,
                    baseTintColor = PureGColors.Primary,
                )
            } else {
                Modifier
            }
            Button(
                onClick = { onPlayClick(current) },
                modifier = buttonModifier,
                shape = ButtonDefaults.shape(shape = playShape),
                colors = ButtonDefaults.colors(
                    containerColor = PureGColors.Primary,
                    // Conteúdo do botão: no MONOCHROME_ADAPTIVE segue o par de alto contraste
                    // da cápsula (branco sobre antracite de dia, preto sobre branco de noite).
                    contentColor = PureGTokens.FocusContent,
                    focusedContainerColor = PureGTokens.FocusSurface,
                    focusedContentColor = PureGTokens.FocusContent,
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.home_continue_watching_play),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun HeroMetaBadge(
    text: String,
    leadingStar: Boolean = false,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.14f), shape)
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (leadingStar) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                // MONOCHROME_ADAPTIVE: a estrela perde o amarelo de marca e passa a branco
                // de alto contraste sobre o scrim escuro do Hero.
                tint = if (PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
                    PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE
                ) {
                    PureGTokens.TextOnDarkScrim
                } else {
                    Color(0xFFFFD54F)
                },
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
        )
    }
}

/**
 * Cartão compacto e leve para a linha "Continuar a Ver" no Ecrã Inicial.
 */
@Composable
fun ContinueWatchingHomeCard(
    item: ContinueWatchingItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .width(236.dp)
            .height(132.dp),
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = TvFocusDefaults.cardColors(
            containerColor = PureGTokens.SurfaceCard,
            focusedContainerColor = PureGTokens.SurfaceCardFocused,
        ),
        border = TvFocusDefaults.cardBorder(cardShape),
        scale = TvFocusDefaults.cardScale(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val artUrl = item.fallbackImageUri ?: item.backdropUrl
            if (!artUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(artUrl)
                        .crossfade(false)
                        .build(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.35f),
                            1.0f to Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.subtitle.isNullOrBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                item.progressPercent?.let { pct ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.25f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((pct / 100f).coerceIn(0.03f, 1f))
                                .background(PureGColors.Primary),
                        )
                    }
                }
            }
        }
    }
}
