package io.pureg.launcher.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGPillShape
import io.pureg.launcher.ui.theme.iconBadgeShapeForTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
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
import io.pureg.launcher.feature.personalmessage.PersonalMessageSyncStatus
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.ui.WallpaperSettingsScreen
import io.pureg.launcher.feature.watchnext.WatchNextPermissionSource
import io.pureg.launcher.feature.watchnext.WatchNextServiceSettingItem
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.FocusSelectionDebouncer
import io.pureg.launcher.ui.components.PersonalMessageUrlDialog
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGScreensaverOverlay
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.components.PureGSwitch
import io.pureg.launcher.ui.components.WeatherCityDialog
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.horizontalFadingEdges
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Referência opcional ao botão de Definições da barra superior para que o primeiro elemento
 * do painel direito permita regressar diretamente para cima por D-Pad.
 */
internal val LocalSettingsTopBarFocusRequester = staticCompositionLocalOf<FocusRequester?> { null }
internal val LocalSettingsActiveCategoryFocusRequester = staticCompositionLocalOf<FocusRequester?> { null }
internal val LocalSettingsFooterFocusRequester = staticCompositionLocalOf<FocusRequester?> { null }
internal val LocalSettingsPanelLastItemFocusRequester = staticCompositionLocalOf<FocusRequester?> { null }
internal val LocalSettingsOnLastItemPlaced = staticCompositionLocalOf<(() -> Unit)?> { null }
internal val LocalSettingsCategoryTabsOnTop = staticCompositionLocalOf { false }
internal val LocalSettingsInlineSubpaneOpen = staticCompositionLocalOf { false }

@Composable
internal fun Modifier.settingsRightPanelItemFocus(
    isFirstItem: Boolean,
    isLastItem: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    isFirstHorizontalChip: Boolean = true,
    isLastHorizontalChip: Boolean = true,
    climbToTopBar: Boolean = isFirstItem,
    prevSiblingFocusRequester: FocusRequester? = null,
    nextSiblingFocusRequester: FocusRequester? = null,
    onFirstItemPlaced: (() -> Unit)? = null,
): Modifier {
    val topBarFocusRequester = LocalSettingsTopBarFocusRequester.current
    val footerFocusRequester = LocalSettingsFooterFocusRequester.current
    val lastItemFocusRequester = LocalSettingsPanelLastItemFocusRequester.current
    val onLastItemPlaced = LocalSettingsOnLastItemPlaced.current
    val tabsOnTop = LocalSettingsCategoryTabsOnTop.current
    val isInlineSubpaneOpen = LocalSettingsInlineSubpaneOpen.current
    val panelLayoutDirection = LocalLayoutDirection.current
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
        .then(
            if (isLastItem && isLastHorizontalChip && lastItemFocusRequester != null) {
                Modifier
                    .focusRequester(lastItemFocusRequester)
                    .then(
                        if (onLastItemPlaced != null) {
                            Modifier.onGloballyPositioned { coords ->
                                if (coords.isAttached) {
                                    onLastItemPlaced()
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
            // Em layout 2 colunas Master-Detail (Material/Glass), ESQUERDA (`start`) regressa à rail
            // (exceto quando um subpainel inline está aberto); no Nothing (tabs no topo), CIMA no 1.º item
            // entra nas tabs (salvo subpainel inline aberto).
            if (tabsOnTop) {
                applyHorizontalFocus(
                    layoutDirection = panelLayoutDirection,
                    start = if (isFirstHorizontalChip) FocusRequester.Cancel else prevSiblingFocusRequester,
                    end = if (isLastHorizontalChip) FocusRequester.Cancel else nextSiblingFocusRequester,
                )
            } else {
                applyHorizontalFocus(
                    layoutDirection = panelLayoutDirection,
                    start = if (isFirstHorizontalChip) {
                        if (isInlineSubpaneOpen) FocusRequester.Cancel else activeCategoryRequester
                    } else {
                        prevSiblingFocusRequester
                    },
                    end = if (isLastHorizontalChip) FocusRequester.Cancel else nextSiblingFocusRequester,
                )
            }
            if (isFirstItem || climbToTopBar) {
                if (tabsOnTop && !isInlineSubpaneOpen) {
                    up = activeCategoryRequester
                } else {
                    up = FocusRequester.Cancel
                }
            }
            if (isLastItem) {
                down = footerFocusRequester ?: FocusRequester.Cancel
            }
        }
}

@Composable
internal fun SettingsSectionGroup(
    title: String,
    modifier: Modifier = Modifier,
    showTopDivider: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showTopDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp)
                    .height(1.dp)
                    .background(scheme.dividerSubtle),
            )
        }
        val isNothing = scheme.profile.isNothing
        val isMaterial = scheme.profile.isMaterial
        Text(
            text = if (isNothing || isMaterial) title.uppercase() else title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = scheme.headlineFont,
                fontWeight = if (isNothing || isMaterial) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = if (isMaterial) 13.sp else 14.sp,
                letterSpacing = when {
                    isNothing -> 1.2.sp
                    isMaterial -> 0.8.sp
                    else -> 0.sp
                },
            ),
            color = if (isNothing) scheme.onSurfaceVariant else scheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/**
 * Política pura (testável em JVM) de visibilidade da seta (`>`) em [SettingsActionCard]:
 * só mostra chevron quando o cartão abre explicitamente um subpainel, diálogo/picker ou ecrã
 * externo **e** está ativo (`enabled = true`).
 */
internal object SettingsActionCardPolicy {
    fun shouldShowChevron(
        showChevron: Boolean,
        enabled: Boolean = true,
    ): Boolean = showChevron && enabled
}

@Composable
internal fun SettingsActionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    accentColor: Color = LocalPureGVisualScheme.current.primary,
    trailingBadge: String? = null,
    subtitleMaxLines: Int = 2,
    enabled: Boolean = true,
    showChevron: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val isMaterial = scheme.profile.isMaterial
    val rowRadius = when {
        isMaterial -> 18.dp
        scheme.profile.isGlass -> 22.dp
        else -> scheme.chipRadius
    }
    val cardShape = RoundedCornerShape(rowRadius)
    val contentAlpha = if (enabled) 1f else 0.55f
    val titleColor = (if (isFocused && enabled) scheme.itemFocusedText else scheme.onSurface).copy(alpha = contentAlpha)
    val subColor = (if (isFocused && enabled) scheme.focusSubtext else scheme.onSurfaceVariant).copy(alpha = contentAlpha)

    val panelLayoutDirection = LocalLayoutDirection.current
    val fallbackCategoryRequester = LocalSettingsActiveCategoryFocusRequester.current
    val tabsOnTop = LocalSettingsCategoryTabsOnTop.current
    val isInlineSubpaneOpen = LocalSettingsInlineSubpaneOpen.current

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isMaterial) 64.dp else 54.dp)
            .focusProperties {
                if (fallbackCategoryRequester != null) {
                    applyHorizontalFocus(
                        layoutDirection = panelLayoutDirection,
                        start = if (tabsOnTop || isInlineSubpaneOpen) FocusRequester.Cancel else fallbackCategoryRequester,
                        end = FocusRequester.Cancel,
                    )
                }
            }
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isMaterial) scheme.surfaceContainer else scheme.itemNormalBg,
            focusedContainerColor = scheme.itemFocusedBg,
            pressedContainerColor = scheme.itemFocusedBg,
        ),
        border = if (isMaterial) {
            ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = cardShape,
                ),
            )
        } else {
            TvFocusDefaults.cardBorder(shape = cardShape)
        },
        scale = if (isMaterial) {
            ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale)
        } else {
            TvFocusDefaults.cardScale(isListRow = true)
        },
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isMaterial) 16.dp else 14.dp, vertical = if (isMaterial) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isMaterial) 14.dp else 12.dp),
        ) {
            val badgeShape = if (isMaterial) CircleShape else RoundedCornerShape(scheme.chipRadius.coerceAtMost(12.dp))
            val badgeBg = when {
                isFocused -> scheme.itemFocusedText.copy(alpha = 0.14f)
                isMaterial -> scheme.surfaceContainerHigh
                else -> scheme.iconBadgeContainer
            }
            val badgeTint = when {
                isFocused -> scheme.itemFocusedText
                isMaterial -> scheme.primary
                else -> scheme.iconBadgeIconTint(accentColor = accentColor, isFocused = false)
            }
            Box(
                modifier = Modifier
                    .size(if (isMaterial) 40.dp else 34.dp)
                    .background(badgeBg, badgeShape),
                contentAlignment = Alignment.Center,
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = badgeTint,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = badgeTint,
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
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                        ),
                        color = subColor,
                        maxLines = subtitleMaxLines,
                        overflow = if (subtitleMaxLines == Int.MAX_VALUE) {
                            TextOverflow.Clip
                        } else {
                            TextOverflow.Ellipsis
                        },
                    )
                }
            }
            if (trailingBadge != null) {
                PureGStatusPill(
                    text = trailingBadge,
                    containerColor = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.16f) else accentColor.copy(alpha = 0.16f),
                    contentColor = when {
                        isFocused -> scheme.itemFocusedText
                        scheme.profile.isNothing -> scheme.onSurface
                        else -> accentColor
                    },
                    modifier = Modifier.widthIn(max = 160.dp),
                )
            }
            if (SettingsActionCardPolicy.shouldShowChevron(showChevron = showChevron, enabled = enabled)) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = subColor,
                    modifier = Modifier.size(20.dp),
                )
            }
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
    subtitleMaxLines: Int = 2,
) {
    var isFocused by remember { mutableStateOf(false) }
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val isMaterial = scheme.profile.isMaterial
    val rowRadius = when {
        isMaterial -> 18.dp
        scheme.profile.isGlass -> 22.dp
        else -> scheme.chipRadius
    }
    val cardShape = RoundedCornerShape(rowRadius)
    val titleColor = if (isFocused) scheme.itemFocusedText else scheme.onSurface
    val subColor = if (isFocused) scheme.focusSubtext else scheme.onSurfaceVariant

    val panelLayoutDirection = LocalLayoutDirection.current
    val fallbackCategoryRequester = LocalSettingsActiveCategoryFocusRequester.current
    val tabsOnTop = LocalSettingsCategoryTabsOnTop.current
    val isInlineSubpaneOpen = LocalSettingsInlineSubpaneOpen.current

    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isMaterial) 64.dp else 54.dp)
            .focusProperties {
                if (fallbackCategoryRequester != null) {
                    applyHorizontalFocus(
                        layoutDirection = panelLayoutDirection,
                        start = if (tabsOnTop || isInlineSubpaneOpen) FocusRequester.Cancel else fallbackCategoryRequester,
                        end = FocusRequester.Cancel,
                    )
                }
            }
            // Auditoria M2: expõe Role.Switch + estado ao TalkBack/uiautomator no nó merged.
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            }
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isMaterial) scheme.surfaceContainer else scheme.itemNormalBg,
            focusedContainerColor = scheme.itemFocusedBg,
            pressedContainerColor = scheme.itemFocusedBg,
        ),
        border = if (isMaterial) {
            ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = cardShape,
                ),
            )
        } else {
            TvFocusDefaults.cardBorder(shape = cardShape)
        },
        scale = if (isMaterial) {
            ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale)
        } else {
            TvFocusDefaults.cardScale(isListRow = true)
        },
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isMaterial) 16.dp else 14.dp, vertical = if (isMaterial) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isMaterial) 14.dp else 12.dp),
        ) {
            val badgeShape = if (isMaterial) CircleShape else RoundedCornerShape(scheme.chipRadius.coerceAtMost(12.dp))
            val badgeBg = when {
                isFocused -> scheme.itemFocusedText.copy(alpha = 0.14f)
                isMaterial -> scheme.surfaceContainerHigh
                else -> scheme.iconBadgeContainer
            }
            Box(
                modifier = Modifier
                    .size(if (isMaterial) 40.dp else 34.dp)
                    .background(badgeBg, badgeShape),
                contentAlignment = Alignment.Center,
            ) {
                val iconTint = when {
                    isFocused -> scheme.itemFocusedText
                    isMaterial -> scheme.primary
                    scheme.profile.isNothing -> if (checked) {
                        io.pureg.launcher.ui.themes.nothing.rememberNothingDotTokens().focusDot
                    } else {
                        scheme.onSurfaceVariant
                    }
                    else -> scheme.iconBadgeIconTint(
                        accentColor = if (checked) scheme.success else scheme.primary,
                    )
                }
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = iconTint,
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
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                        ),
                        color = subColor,
                        maxLines = subtitleMaxLines,
                        overflow = if (subtitleMaxLines == Int.MAX_VALUE) {
                            TextOverflow.Clip
                        } else {
                            TextOverflow.Ellipsis
                        },
                    )
                }
            }
            if (scheme.profile.isNothing) {
                val tokens = io.pureg.launcher.ui.themes.nothing.rememberNothingDotTokens()
                val chipShape = RoundedCornerShape(scheme.chipRadius)
                Row(
                    modifier = Modifier
                        .background(
                            color = when {
                                isFocused -> tokens.focusContent.copy(alpha = 0.14f)
                                checked -> tokens.focusDot.copy(alpha = 0.14f)
                                else -> scheme.surfaceContainerHigh
                            },
                            shape = chipShape,
                        )
                        .border(
                            1.dp,
                            when {
                                isFocused -> tokens.focusContent.copy(alpha = 0.45f)
                                checked -> tokens.focusDot
                                else -> scheme.sheetBorder
                            },
                            chipShape,
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (checked) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(
                                    if (isFocused) tokens.focusContent else tokens.focusDot,
                                    CircleShape,
                                ),
                        )
                    }
                    Text(
                        text = if (checked) "[ON]" else "[OFF]",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = when {
                            isFocused -> tokens.focusContent
                            checked -> scheme.onSurface
                            else -> scheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            } else {
                PureGSwitch(
                    checked = checked,
                    onCheckedChange = null,
                    isParentFocused = isFocused,
                )
            }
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
    var isFocused by remember { mutableStateOf(false) }
    val scheme = LocalPureGVisualScheme.current
    val layoutDirection = LocalLayoutDirection.current
    val fallbackCategoryRequester = LocalSettingsActiveCategoryFocusRequester.current
    val tabsOnTop = LocalSettingsCategoryTabsOnTop.current
    val isInlineSubpaneOpen = LocalSettingsInlineSubpaneOpen.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val isMaterial = scheme.profile.isMaterial
    val rowRadius = when {
        isMaterial -> 18.dp
        scheme.profile.isGlass -> 22.dp
        else -> scheme.chipRadius
    }
    val cardShape = RoundedCornerShape(rowRadius)
    val iconShape = if (isMaterial) CircleShape else RoundedCornerShape(scheme.chipRadius.coerceAtMost(12.dp))
    val titleColor = if (isFocused) scheme.itemFocusedText else scheme.onSurface
    val subColor = if (isFocused) scheme.focusSubtext else scheme.onSurfaceVariant
    val iconRequest = remember(
        service.packageName,
        service.activityName,
        profile.preferRgb565,
    ) {
        AppIconRequest(
            packageName = service.packageName,
            activityName = service.activityName,
            preferBanner = false,
            targetWidthPx = 88,
            targetHeightPx = 88,
            preferRgb565 = profile.preferRgb565,
            padNonAdaptiveIcon = true,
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
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            // Auditoria M2: expõe Role.Switch + estado ao TalkBack/uiautomator no nó merged.
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(service.isEnabled)
            }
            .focusProperties {
                applyHorizontalFocus(
                    layoutDirection = layoutDirection,
                    start = if (tabsOnTop || isInlineSubpaneOpen) FocusRequester.Cancel else fallbackCategoryRequester,
                    end = FocusRequester.Cancel,
                )
            }
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isMaterial) scheme.surfaceContainer else scheme.itemNormalBg,
            focusedContainerColor = scheme.itemFocusedBg,
            pressedContainerColor = scheme.itemFocusedBg,
        ),
        border = if (scheme.profile.isMaterial) {
            ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = cardShape,
                ),
            )
        } else {
            TvFocusDefaults.cardBorder(shape = cardShape)
        },
        scale = if (scheme.profile.isMaterial) {
            ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale)
        } else {
            TvFocusDefaults.cardScale(isListRow = true)
        },
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(iconShape)
                    .background(scheme.surfaceContainerLow),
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
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                    ),
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PureGSwitch(
                checked = service.isEnabled,
                onCheckedChange = null,
                isParentFocused = isFocused,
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
    accentColor: Color = LocalPureGVisualScheme.current.primary,
) {
    val scheme = LocalPureGVisualScheme.current
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val iconTint = scheme.iconBadgeIconTint(accentColor = accentColor)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        colors = SurfaceDefaults.colors(
            containerColor = scheme.cardSurface,
            contentColor = scheme.onSurface,
        ),
        border = Border.None,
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
                    .background(scheme.iconBadgeContainer, RoundedCornerShape(scheme.chipRadius.coerceAtMost(14.dp))),
                contentAlignment = Alignment.Center,
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = iconTint,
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
                    color = scheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                    ),
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> SettingsChipSelectorRow(
    title: String? = null,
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
    segmented: Boolean = false,
    itemFocusRequesters: ((T) -> FocusRequester)? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val fallbackRequesters = remember(options.size) { List(options.size) { FocusRequester() } }
    val resolvedRequesters = options.mapIndexed { index, option ->
        itemFocusRequesters?.invoke(option) ?: fallbackRequesters[index]
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                ),
                color = scheme.onSurface,
            )
        }
        if (segmented) {
            // Faixa segmentada de largura total (layout Stitch): opções com o mesmo peso.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                options.forEachIndexed { index, option ->
                    PureGFilterChip(
                        label = labelProvider(option),
                        selected = option == selectedOption,
                        onClick = { onSelect(option) },
                        fillContainer = true,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .focusRequester(resolvedRequesters[index])
                            .settingsRightPanelItemFocus(
                                isFirstItem = isFirstRow,
                                isLastItem = isLastRow,
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                isFirstHorizontalChip = index == 0,
                                isLastHorizontalChip = index == options.lastIndex,
                                climbToTopBar = isFirstRow,
                                prevSiblingFocusRequester = resolvedRequesters.getOrNull(index - 1),
                                nextSiblingFocusRequester = resolvedRequesters.getOrNull(index + 1),
                                onFirstItemPlaced = onFirstItemPlaced,
                            ),
                    )
                }
            }
            return@Column
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            options.forEachIndexed { index, option ->
                PureGFilterChip(
                    label = labelProvider(option),
                    selected = option == selectedOption,
                    onClick = { onSelect(option) },
                    modifier = Modifier
                        .focusRequester(resolvedRequesters[index])
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == options.lastIndex,
                            climbToTopBar = isFirstRow,
                            prevSiblingFocusRequester = resolvedRequesters.getOrNull(index - 1),
                            nextSiblingFocusRequester = resolvedRequesters.getOrNull(index + 1),
                            onFirstItemPlaced = onFirstItemPlaced,
                        ),
                )
            }
        }
    }
}

/**
 * Seletor visual de forma dos ícones (16:9, Quadrado, Círculo, Squircle, Retângulo suave)
 * com pré-visualização ao vivo do ícone oficial da PureG Launcher em todos os 3 temas.
 */
@Composable
internal fun SettingsAppIconShapePreviewRow(
    title: String,
    selectedShape: AppIconShape,
    onSelect: (AppIconShape) -> Unit,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val options = AppIconShape.entries
    val requesters = remember(options.size) { List(options.size) { FocusRequester() } }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.headlineFont),
            color = scheme.onSurface,
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(startWidth = 14.dp, endWidth = 14.dp, enabled = !ultraLight)
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(
                items = options,
                key = { _, option -> option.name },
                contentType = { _, _ -> "icon_shape_preview" },
            ) { index, shapeOption ->
                val isSelected = shapeOption == selectedShape
                AppIconVisualPreviewCard(
                    label = stringResource(shapeOption.labelRes),
                    previewShape = shapeOption,
                    sizeScale = 1.0f,
                    selected = isSelected,
                    onClick = { onSelect(shapeOption) },
                    modifier = Modifier
                        .focusRequester(requesters[index])
                        .settingsRightPanelItemFocus(
                            isFirstItem = false,
                            isLastItem = false,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == options.lastIndex,
                            climbToTopBar = false,
                            prevSiblingFocusRequester = requesters.getOrNull(index - 1),
                            nextSiblingFocusRequester = requesters.getOrNull(index + 1),
                        ),
                )
            }
        }
    }
}

/**
 * Seletor visual de tamanho dos ícones (Pequeno, Médio, Grande) usando a forma selecionada
 * com o ícone oficial da PureG Launcher em todos os 3 temas.
 */
@Composable
internal fun SettingsAppIconSizePreviewRow(
    title: String,
    selectedSize: AppIconSize,
    previewShape: AppIconShape,
    onSelect: (AppIconSize) -> Unit,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val options = AppIconSize.entries
    val requesters = remember(options.size) { List(options.size) { FocusRequester() } }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.headlineFont),
            color = scheme.onSurface,
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(startWidth = 14.dp, endWidth = 14.dp, enabled = !ultraLight)
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(
                items = options,
                key = { _, option -> option.name },
                contentType = { _, _ -> "icon_size_preview" },
            ) { index, sizeOption ->
                val isSelected = sizeOption == selectedSize
                val sizeScale = when (sizeOption) {
                    AppIconSize.SMALL -> 0.80f
                    AppIconSize.MEDIUM -> 1.00f
                    AppIconSize.LARGE -> 1.18f
                }
                AppIconVisualPreviewCard(
                    label = stringResource(sizeOption.labelRes),
                    previewShape = previewShape,
                    sizeScale = sizeScale,
                    selected = isSelected,
                    onClick = { onSelect(sizeOption) },
                    modifier = Modifier
                        .focusRequester(requesters[index])
                        .settingsRightPanelItemFocus(
                            isFirstItem = false,
                            isLastItem = false,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == options.lastIndex,
                            climbToTopBar = false,
                            prevSiblingFocusRequester = requesters.getOrNull(index - 1),
                            nextSiblingFocusRequester = requesters.getOrNull(index + 1),
                        ),
                )
            }
        }
    }
}

@Composable
private fun AppIconVisualPreviewCard(
    label: String,
    previewShape: AppIconShape,
    sizeScale: Float,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = io.pureg.launcher.core.performance.LocalPerformanceProfile.current.ultraLightActive
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = previewShape.composeShape()
    val baseHeight = 60f
    val tileHeight = (baseHeight * sizeScale).dp
    val minTileWidth = (baseHeight * sizeScale * previewShape.aspectRatio)
        .coerceAtLeast(66f * sizeScale)
        .dp

    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier
            .height(tileHeight)
            .widthIn(min = minTileWidth)
            .onFocusChanged { isFocused = it.isFocused },
        shape = SelectableSurfaceDefaults.shape(shape = cardShape),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = scheme.surfaceContainerLow,
            contentColor = scheme.onSurface,
            selectedContainerColor = scheme.itemSelectedBg,
            selectedContentColor = scheme.itemSelectedText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            focusedSelectedContainerColor = scheme.itemFocusedBg,
            focusedSelectedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = SelectableSurfaceDefaults.border(
            border = if (selected) {
                Border(BorderStroke(1.5.dp, scheme.itemSelectedBorder), shape = cardShape)
            } else {
                Border.None
            },
            selectedBorder = Border(BorderStroke(1.5.dp, scheme.itemSelectedBorder), shape = cardShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
            focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
            selectedScale = 1.0f,
            focusedSelectedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = if (sizeScale < 0.9f) 12.sp else 13.sp,
                ),
                color = when {
                    isFocused -> scheme.itemFocusedText
                    selected -> scheme.itemSelectedText
                    else -> scheme.onSurface
                },
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Seletor direto dos 3 temas oficiais (**PureG Material**, **PureG Glass**, **PureG Nothing**),
 * com pré-visualização visual compacta e navegação horizontal/vertical D-Pad completa.
 */
@Composable
internal fun SettingsThemeDirectSelectorRow(
    selectedMode: MenuThemeMode,
    onSelect: (MenuThemeMode) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
    onFirstItemPlaced: (() -> Unit)? = null,
    modeFocusRequesters: Map<MenuThemeMode, FocusRequester> = emptyMap(),
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val fallbackRequesters = remember { List(MenuThemeMode.entries.size) { FocusRequester() } }
    val itemRequesters = MenuThemeMode.entries.mapIndexed { index, mode ->
        modeFocusRequesters[mode] ?: fallbackRequesters[index]
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        val stackCards = maxWidth < 380.dp
        val renderThemeCard: @Composable (Int, MenuThemeMode, Modifier) -> Unit = { index, mode, itemModifier ->
            val isSelected = mode == selectedMode
            val swatchBrush = when (mode) {
                MenuThemeMode.GOOGLE_TV -> Brush.linearGradient(
                    listOf(Color(0xFF0B57D0), Color(0xFFA8C7FA)),
                )
                MenuThemeMode.LIQUID_GLASS -> Brush.linearGradient(
                    listOf(Color(0xFF0E6BA8), Color(0xFF99CBFF)),
                )
                MenuThemeMode.NOTHING_OS -> Brush.linearGradient(
                    listOf(Color(0xFF121215), Color(0xFFD71921)),
                )
            }
            val (labelRes, descRes, iconRes) = when (mode) {
                MenuThemeMode.GOOGLE_TV -> Triple(
                    R.string.settings_menu_theme_google_tv,
                    R.string.settings_menu_theme_material_desc,
                    R.drawable.ic_layers,
                )
                MenuThemeMode.LIQUID_GLASS -> Triple(
                    R.string.settings_menu_theme_liquid_glass,
                    R.string.settings_menu_theme_glass_desc,
                    R.drawable.ic_palette,
                )
                MenuThemeMode.NOTHING_OS -> Triple(
                    R.string.settings_menu_theme_nothing_os,
                    R.string.settings_menu_theme_nothing_desc,
                    R.drawable.ic_screensaver,
                )
            }
            val cardShape = RoundedCornerShape(scheme.cardRadius)
            var isFocused by remember(mode) { mutableStateOf(false) }

            Surface(
                selected = isSelected,
                onClick = { onSelect(mode) },
                modifier = itemModifier
                    .pointerInput(mode) {
                        detectTapGestures { onSelect(mode) }
                    }
                    .focusRequester(itemRequesters[index])
                    .onFocusChanged { isFocused = it.isFocused }
                    .settingsRightPanelItemFocus(
                        isFirstItem = if (stackCards) isFirstRow && index == 0 else isFirstRow,
                        isLastItem = if (stackCards) isLastRow && index == MenuThemeMode.entries.lastIndex else isLastRow,
                        rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                        activeCategoryRequester = activeCategoryRequester,
                        isFirstHorizontalChip = stackCards || index == 0,
                        isLastHorizontalChip = stackCards || index == MenuThemeMode.entries.lastIndex,
                        climbToTopBar = if (stackCards) isFirstRow && index == 0 else isFirstRow,
                        prevSiblingFocusRequester = if (stackCards) null else itemRequesters.getOrNull(index - 1),
                        nextSiblingFocusRequester = if (stackCards) null else itemRequesters.getOrNull(index + 1),
                        onFirstItemPlaced = if (index == 0 || !stackCards) onFirstItemPlaced else null,
                    ),
                shape = SelectableSurfaceDefaults.shape(shape = cardShape),
                colors = SelectableSurfaceDefaults.colors(
                    containerColor = if (scheme.profile.isMaterial) scheme.surfaceContainerHigh else scheme.itemNormalBg,
                    contentColor = scheme.itemNormalText,
                    selectedContainerColor = if (scheme.profile.isMaterial) scheme.primaryContainer else scheme.itemSelectedBg,
                    selectedContentColor = if (scheme.profile.isMaterial) scheme.onPrimaryContainer else scheme.itemSelectedText,
                    focusedContainerColor = scheme.itemFocusedBg,
                    focusedContentColor = scheme.itemFocusedText,
                    focusedSelectedContainerColor = scheme.itemFocusedBg,
                    focusedSelectedContentColor = scheme.itemFocusedText,
                ),
                border = SelectableSurfaceDefaults.border(
                    border = Border.None,
                    selectedBorder = if (scheme.profile.isMaterial) Border.None else Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = cardShape),
                    focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
                    focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
                ),
                scale = SelectableSurfaceDefaults.scale(
                    focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
                    selectedScale = 1.0f,
                    focusedSelectedScale = if (ultraLight) 1.0f else scheme.focusScale,
                ),
            ) {
                val primaryTextColor = when {
                    isFocused -> scheme.itemFocusedText
                    isSelected && scheme.profile.isMaterial -> scheme.onPrimaryContainer
                    isSelected -> scheme.itemSelectedText
                    else -> scheme.onSurface
                }
                val subTextColor = when {
                    isFocused -> scheme.itemFocusedText.copy(alpha = 0.85f)
                    isSelected && scheme.profile.isMaterial -> scheme.onPrimaryContainer.copy(alpha = 0.85f)
                    isSelected -> scheme.itemSelectedText.copy(alpha = 0.85f)
                    else -> scheme.onSurfaceVariant
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(swatchBrush, RoundedCornerShape(10.dp))
                                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = scheme.notificationBadgeFg,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (isFocused) scheme.itemFocusedText else primaryTextColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        ),
                        color = primaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(descRes),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = subTextColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (stackCards) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MenuThemeMode.entries.forEachIndexed { index, mode ->
                    renderThemeCard(index, mode, Modifier.fillMaxWidth())
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MenuThemeMode.entries.forEachIndexed { index, mode ->
                    renderThemeCard(index, mode, Modifier.weight(1f))
                }
            }
        }
    }
}
