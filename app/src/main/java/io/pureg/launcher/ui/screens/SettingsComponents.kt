package io.pureg.launcher.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import io.pureg.launcher.ui.theme.LocalMaterialPalette
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.PureGPillShape
import io.pureg.launcher.ui.theme.iconBadgeShapeForTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.debloat.DebloatFeatureProvider
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.feature.personalmessage.PersonalMessageSyncStatus
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.ui.WallpaperSettingsScreen
import io.pureg.launcher.feature.watchnext.WatchNextPermissionSource
import io.pureg.launcher.feature.watchnext.WatchNextServiceSettingItem
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.about.AboutSettingsPane
import io.pureg.launcher.ui.components.FocusSelectionDebouncer
import io.pureg.launcher.ui.components.PersonalMessageUrlDialog
import io.pureg.launcher.ui.components.PrivateDnsDialog
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGScreensaverOverlay
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.components.PureGSwitch
import io.pureg.launcher.ui.components.WeatherCityDialog
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Referência opcional ao botão de Definições da barra superior para que o primeiro elemento
 * do painel direito permita regressar diretamente para cima por D-Pad.
 */
internal val LocalSettingsTopBarFocusRequester = staticCompositionLocalOf<FocusRequester?> { null }

@Composable
internal fun Modifier.settingsRightPanelItemFocus(
    isFirstItem: Boolean,
    isLastItem: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    isFirstHorizontalChip: Boolean = true,
    isLastHorizontalChip: Boolean = true,
    climbToTopBar: Boolean = isFirstItem,
    onFirstItemPlaced: (() -> Unit)? = null,
): Modifier {
    val topBarFocusRequester = LocalSettingsTopBarFocusRequester.current
    return this
        .then(
            if (isFirstItem && isFirstHorizontalChip) {
                Modifier
                    .focusRequester(rightPanelFirstItemRequester)
                    .then(
                        if (onFirstItemPlaced != null) {
                            Modifier.onGloballyPositioned { coords ->
                                if (coords.isAttached) {
                                    onFirstItemPlaced()
                                }
                            }
                        } else {
                            Modifier
                        },
                    )
            } else {
                Modifier
            },
        )
        .focusProperties {
            // Layout em 3 níveis verticais: o conteúdo ocupa toda a largura do cartão principal.
            // ESQUERDA/DIREITA nos limites permanecem no cartão; CIMA no 1.º item regressa sempre
            // à categoria atualmente ativa na barra horizontal das Definições.
            if (isFirstHorizontalChip) {
                left = FocusRequester.Cancel
            }
            if (isLastHorizontalChip) {
                right = FocusRequester.Cancel
            }
            if (climbToTopBar) {
                up = topBarFocusRequester ?: activeCategoryRequester
            }
            if (isLastItem) {
                down = FocusRequester.Cancel
            }
        }
}

@Composable
internal fun SettingsSubsectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            shadow = PureGTokens.TextShadow,
        ),
        color = PureGTokens.WallpaperText,
        modifier = modifier.padding(top = 6.dp, start = 4.dp),
    )
}


@Composable
internal fun SettingsActionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    accentColor: Color = PureGColors.Primary,
    trailingBadge: String? = null,
) {
    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceHigh,
            pressedContainerColor = PureGColors.SurfaceHigh,
        ),
        border = TvFocusDefaults.cardBorder(shape = cardShape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PureGColors.SurfaceLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = PureGColors.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                        ),
                        color = PureGColors.OnSurfaceMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailingBadge != null) {
                PureGStatusPill(
                    text = trailingBadge,
                    containerColor = accentColor.copy(alpha = 0.16f),
                    contentColor = accentColor,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = PureGColors.OnSurfaceMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
) {
    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceHigh,
            pressedContainerColor = PureGColors.SurfaceHigh,
        ),
        border = TvFocusDefaults.cardBorder(shape = cardShape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PureGColors.SurfaceLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = if (checked) PureGColors.Secondary else PureGColors.Primary,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = if (checked) PureGColors.Secondary else PureGColors.Primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = PureGColors.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                        ),
                        color = PureGColors.OnSurfaceMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            PureGSwitch(
                checked = checked,
                onCheckedChange = null,
            )
        }
    }
}

@Composable
internal fun SettingsServiceToggleCard(
    service: WatchNextServiceSettingItem,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = LocalPerformanceProfile.current
    val cardShape = RoundedCornerShape(18.dp)
    val iconShape = RoundedCornerShape(10.dp)
    val monochromeActive = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE
    val iconRequest = remember(
        service.packageName,
        service.activityName,
        profile.preferRgb565,
        monochromeActive,
    ) {
        AppIconRequest(
            packageName = service.packageName,
            activityName = service.activityName,
            preferBanner = false,
            targetWidthPx = 88,
            targetHeightPx = 88,
            preferRgb565 = profile.preferRgb565,
            padNonAdaptiveIcon = true,
            monochromeActive = monochromeActive,
        )
    }
    val subtitle = when {
        service.availableItemsCount == 1 ->
            stringResource(R.string.settings_watch_next_service_items_one)
        service.availableItemsCount > 1 ->
            stringResource(R.string.settings_watch_next_service_items_count, service.availableItemsCount)
        else ->
            stringResource(R.string.settings_watch_next_service_no_items)
    }

    Surface(
        onClick = { onCheckedChange(!service.isEnabled) },
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceHigh,
            pressedContainerColor = PureGColors.SurfaceHigh,
        ),
        border = TvFocusDefaults.cardBorder(shape = cardShape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(iconShape)
                    .background(PureGColors.SurfaceLow),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = iconRequest,
                    contentDescription = service.appLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = service.appLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = PureGColors.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                    ),
                    color = PureGColors.OnSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PureGSwitch(
                checked = service.isEnabled,
                onCheckedChange = null,
            )
        }
    }
}

@Composable
internal fun SettingsInfoCard(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    accentColor: Color = PureGColors.Primary,
) {
    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        colors = SurfaceDefaults.colors(
            containerColor = PureGTokens.SurfacePanel,
            contentColor = PureGTokens.OnSurface,
        ),
        border = Border(BorderStroke(1.dp, PureGTokens.BorderSubtle)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PureGColors.SurfaceLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = PureGColors.OnSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                    ),
                    color = PureGColors.OnSurfaceMuted,
                )
            }
        }
    }
}

@Composable
internal fun <T> SettingsChipSelectorRow(
    title: String,
    options: List<T>,
    selectedOption: T?,
    keySelector: (T) -> String,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
    onFirstItemPlaced: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                shadow = PureGTokens.TextShadow,
            ),
            color = PureGTokens.WallpaperText,
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = options,
                key = { _, option -> keySelector(option) },
            ) { index, option ->
                PureGFilterChip(
                    label = labelProvider(option),
                    selected = option == selectedOption,
                    onClick = { onSelect(option) },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = isFirstRow,
                        isLastItem = isLastRow,
                        rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                        activeCategoryRequester = activeCategoryRequester,
                        isFirstHorizontalChip = index == 0,
                        isLastHorizontalChip = index == options.lastIndex,
                        // Apenas o primeiro chip de uma fila que abre a secção sobe à barra
                        // superior. Os restantes sobem para o item anterior (a própria fila),
                        // evitando que o OK/destaque fique desalinhado do chip focado.
                        climbToTopBar = isFirstRow && index == 0,
                        onFirstItemPlaced = onFirstItemPlaced,
                    ),
                )
            }
        }
    }
}

/**
 * Secção expansível estilo Nuvio dentro do cartão único de Definições:
 * - Cabeçalho focável com ícone, título, descrição, chip de resumo e estado (`Aberta ⌄` / `Fechada ›`).
 * - Quando aberta, exibe o conteúdo interno com padding generoso para nunca cortar anéis de foco.
 */
@Composable
internal fun SettingsAccordionSection(
    title: String,
    description: String,
    summary: String,
    isOpen: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    headerModifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sectionShape = MaterialTheme.shapes.medium
    val containerColor = if (isOpen) PureGTokens.SurfaceElevated else PureGTokens.SurfacePanel
    val borderColor = if (isOpen) PureGTokens.BorderStrong else PureGTokens.BorderSoft

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor, sectionShape)
            .border(1.dp, borderColor, sectionShape),
    ) {
        Surface(
            onClick = onToggle,
            modifier = headerModifier.fillMaxWidth(),
            shape = ClickableSurfaceDefaults.shape(shape = sectionShape),
            colors = TvFocusDefaults.cardColors(
                containerColor = Color.Transparent,
                focusedContainerColor = PureGTokens.SurfaceCardFocused,
                pressedContainerColor = PureGTokens.SurfaceCardFocused,
            ),
            border = TvFocusDefaults.cardBorder(shape = sectionShape),
            scale = TvFocusDefaults.cardScale(isListRow = true),
            glow = ClickableSurfaceDefaults.glow(glow = Glow.None, focusedGlow = Glow.None),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val badgeShape = iconBadgeShapeForTheme(PureGTokens.activeTheme)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(PureGTokens.IconBadgeContainer, badgeShape)
                        .border(1.dp, PureGTokens.IconBadgeBorder, badgeShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (iconVector != null) {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            tint = PureGTokens.IconBadgeTint,
                            modifier = Modifier.size(20.dp),
                        )
                    } else if (iconRes != null) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = PureGTokens.IconBadgeTint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                        ),
                        color = PureGTokens.OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = PureGTokens.OnSurfaceSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PureGStatusPill(
                    text = summary,
                    containerColor = PureGTokens.SurfacePanel,
                    contentColor = PureGTokens.TextIce,
                )
                PureGStatusPill(
                    text = stringResource(
                        if (isOpen) R.string.settings_section_state_open else R.string.settings_section_state_closed,
                    ),
                    containerColor = if (isOpen) PureGTokens.PrimaryContainer else PureGTokens.SurfacePanel,
                    contentColor = if (isOpen) PureGTokens.PrimaryFixed else PureGTokens.OnSurfaceSecondary,
                )
            }
        }

        if (isOpen) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PureGTokens.BorderSoft),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

/**
 * Seletor visual das 3 variantes do **PureG Material** (`Tonal`, `Expressive`, `OLED / Slate`),
 * com amostra cromática e descrição fiel a `material-lab.html`.
 */
@Composable
internal fun SettingsMaterialVariantSelectorRow(
    title: String,
    selectedVariant: MaterialVariant,
    onSelect: (MaterialVariant) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val isMaterial = PureGTokens.activeTheme == MenuThemeMode.GOOGLE_TV
    val materialPalette = LocalMaterialPalette.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(shadow = PureGTokens.TextShadow),
            color = PureGTokens.WallpaperText,
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = MaterialVariant.entries,
                key = { _, variant -> variant.storedValue },
            ) { index, variant ->
                val isSelected = variant == selectedVariant
                val swatchBrush = when (variant) {
                    MaterialVariant.TONAL -> Brush.linearGradient(
                        listOf(Color(0xFF3359D4), Color(0xFF3BB8CC)),
                    )
                    MaterialVariant.EXPRESSIVE -> Brush.linearGradient(
                        listOf(Color(0xFF4F118C), Color(0xFFF420A6), Color(0xFFFA6E5F)),
                    )
                    MaterialVariant.OLED -> Brush.linearGradient(
                        listOf(Color(0xFF000000), Color(0xFF3BB8CC), Color(0xFFFFFFFF)),
                    )
                }
                val (labelRes, descRes) = when (variant) {
                    MaterialVariant.TONAL -> R.string.settings_material_variant_tonal to R.string.settings_material_variant_tonal_desc
                    MaterialVariant.EXPRESSIVE -> R.string.settings_material_variant_expressive to R.string.settings_material_variant_expressive_desc
                    MaterialVariant.OLED -> R.string.settings_material_variant_oled to R.string.settings_material_variant_oled_desc
                }
                val cardShape = MaterialTheme.shapes.small
                var isFocused by remember { mutableStateOf(false) }
                val focusWidth = if (isMaterial) materialPalette.focusRingWidth else 2.5.dp
                val oledDaySelected = isMaterial &&
                    materialPalette.variant == MaterialVariant.OLED &&
                    !materialPalette.isNight

                Surface(
                    selected = isSelected,
                    onClick = { onSelect(variant) },
                    modifier = Modifier
                        .widthIn(min = 240.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == MaterialVariant.entries.lastIndex,
                            climbToTopBar = isFirstRow && index == 0,
                        ),
                    shape = SelectableSurfaceDefaults.shape(shape = cardShape),
                    colors = TvFocusDefaults.chipColors(),
                    border = SelectableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, PureGTokens.BorderSoft), shape = cardShape),
                        selectedBorder = Border.None,
                        focusedBorder = Border(BorderStroke(focusWidth, PureGTokens.FocusBorderBrush), shape = cardShape),
                        focusedSelectedBorder = Border(BorderStroke(focusWidth, PureGTokens.FocusBorderBrush), shape = cardShape),
                    ),
                    scale = TvFocusDefaults.chipScale(),
                ) {
                    val primaryTextColor = when {
                        isFocused -> PureGTokens.FocusContent
                        isSelected && oledDaySelected -> Color.White
                        isSelected -> PureGTokens.OnSurface
                        else -> PureGTokens.OnSurfaceSecondary
                    }
                    val subTextColor = when {
                        isFocused -> PureGTokens.FocusContent.copy(alpha = 0.85f)
                        isSelected && oledDaySelected -> Color(0xFFCBD5E1)
                        else -> PureGTokens.TextSecondaryMuted
                    }
                    Row(
                        modifier = Modifier
                            .then(
                                if (isFocused) {
                                    Modifier.background(PureGTokens.FocusChipBackgroundBrush, cardShape)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .background(swatchBrush, CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                ),
                                color = primaryTextColor,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = subTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
