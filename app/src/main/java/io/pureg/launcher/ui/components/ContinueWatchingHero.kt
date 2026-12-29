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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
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
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults
import androidx.compose.ui.graphics.takeOrElse
import java.util.Locale
import androidx.compose.ui.graphics.luminance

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

    fun supportsHeroBackdrop(profile: PureGDesignProfile): Boolean =
        profile == PureGDesignProfile.GLASS_CRISTAL

    fun shouldShowHeroBackdrop(
        heroEnabled: Boolean,
        ultraLightActive: Boolean,
        activeItem: ContinueWatchingItem?,
        profile: PureGDesignProfile = PureGDesignProfile.GLASS_CRISTAL,
    ): Boolean {
        return supportsHeroBackdrop(profile) && heroEnabled && !ultraLightActive && activeItem != null
    }

    fun shouldFetchHeroBackdrop(
        heroEnabled: Boolean,
        ultraLightActive: Boolean,
        tmdbEnrichmentEnabled: Boolean,
        profile: PureGDesignProfile,
        hasCandidate: Boolean,
    ): Boolean {
        return supportsHeroBackdrop(profile) &&
            heroEnabled &&
            !ultraLightActive &&
            tmdbEnrichmentEnabled &&
            hasCandidate
    }

    fun resolveBackdropUrl(
        heroEnabled: Boolean,
        ultraLightActive: Boolean,
        activeItem: ContinueWatchingItem?,
        profile: PureGDesignProfile = PureGDesignProfile.GLASS_CRISTAL,
    ): String? {
        if (!shouldShowHeroBackdrop(heroEnabled, ultraLightActive, activeItem, profile)) return null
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
    val scheme = LocalPureGVisualScheme.current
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
    val leftScrimBrush = remember(scheme.profile, scheme.isDay, scheme.surface) {
        if (scheme.isDay && scheme.profile.isGlass) {
            Brush.horizontalGradient(
                0.0f to scheme.surface.copy(alpha = 0.52f),
                0.48f to scheme.surface.copy(alpha = 0.24f),
                1.0f to Color.Transparent,
            )
        } else if (scheme.isDay) {
            Brush.horizontalGradient(
                0.0f to scheme.surface.copy(alpha = 0.92f),
                0.50f to scheme.surface.copy(alpha = 0.68f),
                1.0f to scheme.surface.copy(alpha = 0.36f),
            )
        } else {
            Brush.horizontalGradient(
                0.0f to Color.Black.copy(alpha = 0.86f),
                0.45f to Color.Black.copy(alpha = 0.56f),
                1.0f to Color.Black.copy(alpha = 0.18f),
            )
        }
    }
    val bottomScrimBrush = remember(scheme.profile, scheme.isDay, scheme.surface) {
        if (scheme.isDay && scheme.profile.isGlass) {
            Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.58f to scheme.surface.copy(alpha = 0.16f),
                1.0f to scheme.surface.copy(alpha = 0.42f),
            )
        } else if (scheme.isDay) {
            Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.52f to scheme.surface.copy(alpha = 0.44f),
                1.0f to scheme.surface.copy(alpha = 0.88f),
            )
        } else {
            Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.55f to Color.Black.copy(alpha = 0.35f),
                1.0f to Color.Black.copy(alpha = 0.84f),
            )
        }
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
    splitPreviewImageUrl: String? = null,
    playFocusRequester: FocusRequester? = null,
    backToQueueFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    useSplitCard: Boolean = false,
    cardBgColor: Color = Color.Unspecified,
    cardBorderColor: Color = Color.Unspecified,
    headlineColor: Color? = null,
    subtitleColor: Color? = null,
) {
    AnimatedVisibility(
        visible = visible && item != null,
        enter = fadeIn(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(160)),
        modifier = modifier,
    ) {
        val current = item ?: return@AnimatedVisibility
        val context = LocalContext.current
        val layoutDirection = LocalLayoutDirection.current
        val profile = LocalPerformanceProfile.current
        val scheme = LocalPureGVisualScheme.current
        val resolvedCardBg = cardBgColor.takeOrElse { scheme.hudSurface }
        val resolvedCardBorder = cardBorderColor.takeOrElse { scheme.hudBorder }
        val resolvedHeadline = headlineColor ?: if (useSplitCard) scheme.wallpaperText else if (scheme.isDay) scheme.onSurface else scheme.wallpaperText
        val resolvedSubtitle = subtitleColor ?: if (useSplitCard) scheme.wallpaperTextMuted else if (scheme.isDay) scheme.onSurfaceVariant else scheme.wallpaperTextMuted
        val isDarkText = resolvedHeadline.luminance() < 0.5f

        val infoContent: @Composable (Modifier) -> Unit = { containerMod ->
            Column(
                modifier = containerMod,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (current.appLabel.isNotBlank()) {
                        HeroMetaBadge(text = current.appLabel, accentTint = true, darkTextSurface = isDarkText)
                    }
                    if (!current.subtitle.isNullOrBlank()) {
                        Text(
                            text = current.subtitle,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = scheme.labelFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                            ),
                            color = resolvedSubtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    current.rating?.let { rating ->
                        HeroMetaBadge(
                            text = String.format(Locale.US, "%.1f", rating),
                            leadingStar = true,
                            darkTextSurface = isDarkText,
                        )
                    }
                    current.releaseYear?.let { year ->
                        HeroMetaBadge(text = year.toString(), darkTextSurface = isDarkText)
                    }
                }

                if (!current.logoUrl.isNullOrBlank() && !useSplitCard) {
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
                            fontFamily = if (scheme.profile.isNothing) scheme.headlineFont else scheme.displayFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (useSplitCard) 28.sp else 30.sp,
                            lineHeight = if (useSplitCard) 34.sp else 36.sp,
                            shadow = if (isDarkText) null else scheme.wallpaperTextShadow,
                        ),
                        color = resolvedHeadline,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (current.genres.isNotEmpty() && !useSplitCard) {
                    Text(
                        text = current.genres.take(3).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                        color = resolvedSubtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!useSplitCard) {
                    current.progressPercent?.let { pct ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.home_continue_watching_progress, pct),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.labelFont,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = resolvedHeadline,
                            )
                            Box(
                                modifier = Modifier
                                    .width(240.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(resolvedHeadline.copy(alpha = 0.22f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth((pct / 100f).coerceIn(0.02f, 1f))
                                        .background(scheme.primary),
                                )
                            }
                        }
                    }
                }

                if (!current.overview.isNullOrBlank()) {
                    Text(
                        text = current.overview,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        ),
                        color = resolvedSubtitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Botão Reproduzir no padrão visual do tema ativo + anel D-Pad 3.dp / 1.03f
                var playFocused by remember { mutableStateOf(false) }
                val playShape = RoundedCornerShape(scheme.pillRadius)
                val ctaMod = Modifier
                    .padding(top = 4.dp)
                    .then(
                        if (playFocusRequester != null) {
                            Modifier.focusRequester(playFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                    .focusProperties {
                        if (upFocusRequester != null) {
                            up = upFocusRequester
                        }
                        if (backToQueueFocusRequester != null) {
                            applyHorizontalFocus(
                                layoutDirection = layoutDirection,
                                start = backToQueueFocusRequester,
                            )
                        }
                    }
                    .onFocusChanged { playFocused = it.isFocused }
                Surface(
                    onClick = { onPlayClick(current) },
                    modifier = ctaMod,
                    shape = ClickableSurfaceDefaults.shape(shape = playShape),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (scheme.profile == PureGDesignProfile.MATERIAL_TONAL) {
                            scheme.primary
                        } else {
                            Color.Transparent
                        },
                        contentColor = if (scheme.profile == PureGDesignProfile.MATERIAL_TONAL) {
                            scheme.onPrimary
                        } else {
                            Color.White
                        },
                        focusedContainerColor = scheme.itemFocusedBg,
                        focusedContentColor = scheme.itemFocusedText,
                        pressedContainerColor = scheme.itemFocusedBg,
                        pressedContentColor = scheme.itemFocusedText,
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(
                            border = BorderStroke(scheme.selectedBorderWidth, if (isDarkText) scheme.sheetBorder else scheme.hudBorder),
                            shape = playShape,
                        ),
                        focusedBorder = Border(
                            border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                            shape = playShape,
                        ),
                    ),
                    scale = ClickableSurfaceDefaults.scale(
                        focusedScale = if (profile.ultraLightActive) 1.0f else scheme.focusScale,
                    ),
                ) {
                    val useSolidPrimary = playFocused ||
                        scheme.profile == PureGDesignProfile.MATERIAL_TONAL
                    val ctaTextColor = when {
                        playFocused -> scheme.itemFocusedText
                        useSolidPrimary -> scheme.onPrimary
                        else -> Color.White
                    }
                    Row(
                        modifier = Modifier
                            .then(
                                if (useSolidPrimary) {
                                    Modifier
                                } else {
                                    Modifier.background(
                                        brush = scheme.accentBarBrush,
                                        shape = playShape,
                                    )
                                },
                            )
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = ctaTextColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(
                                if (useSplitCard) R.string.watch_next_resume_button else R.string.home_continue_watching_play,
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = scheme.labelFont,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = ctaTextColor,
                        )
                    }
                }
            }
        }

        if (useSplitCard) {
            val cardShape = RoundedCornerShape(scheme.cardRadius)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cardShape)
                    .background(resolvedCardBg)
                    .border(BorderStroke(1.dp, resolvedCardBorder), cardShape),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Metade superior: imagem panorâmica 16:9 + scrim suave + selo de progresso
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.56f),
                    ) {
                        val previewArt = splitPreviewImageUrl?.takeIf { it.isNotBlank() }
                            ?: current.preferredHeroBackdropUrl
                        if (!previewArt.isNullOrBlank()) {
                            val preferRgb565 = profile.preferRgb565
                            val previewReq = remember(context, previewArt, preferRgb565) {
                                ImageRequest.Builder(context)
                                    .data(previewArt)
                                    .size(960, 540)
                                    .allowRgb565(preferRgb565)
                                    .bitmapConfig(if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
                                    .crossfade(true)
                                    .build()
                            }
                            AsyncImage(
                                model = previewReq,
                                contentDescription = current.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(scheme.surfaceContainerHigh),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.52f to Color.Black.copy(alpha = 0.34f),
                                        1.0f to Color.Black.copy(alpha = 0.78f),
                                    ),
                                ),
                        )
                        current.progressPercent?.let { pct ->
                            val badgeShape = CircleShape
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(18.dp)
                                    .background(scheme.hudSurface, badgeShape)
                                    .border(BorderStroke(1.dp, scheme.hudBorder), badgeShape)
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(scheme.primary, CircleShape),
                                )
                                Text(
                                    text = stringResource(R.string.home_continue_watching_progress, pct),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = scheme.primary,
                                )
                            }
                        }
                    }

                    // Metade inferior: metadados, título e CTA
                    infoContent(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                    )
                }
            }
        } else {
            infoContent(
                Modifier
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 48.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun HeroMetaBadge(
    text: String,
    leadingStar: Boolean = false,
    accentTint: Boolean = false,
    darkTextSurface: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = CircleShape
    val bgColor = when {
        darkTextSurface && accentTint -> scheme.primaryContainer
        darkTextSurface -> scheme.surfaceContainerHighest
        accentTint -> scheme.primary.copy(alpha = 0.24f)
        else -> scheme.wallpaperText.copy(alpha = 0.14f)
    }
    val borderColor = when {
        darkTextSurface && accentTint -> scheme.primary.copy(alpha = 0.45f)
        darkTextSurface -> scheme.outlineVariant
        accentTint -> scheme.primary.copy(alpha = 0.45f)
        else -> scheme.wallpaperText.copy(alpha = 0.22f)
    }
    val textColor = when {
        darkTextSurface && accentTint -> scheme.onPrimaryContainer
        darkTextSurface -> scheme.onSurface
        accentTint -> scheme.primaryFixed
        else -> scheme.wallpaperText
    }
    Row(
        modifier = Modifier
            .background(color = bgColor, shape = shape)
            .border(border = BorderStroke(1.dp, borderColor), shape = shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (leadingStar) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = if (darkTextSurface) scheme.primary else scheme.tertiary,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = scheme.labelFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}

