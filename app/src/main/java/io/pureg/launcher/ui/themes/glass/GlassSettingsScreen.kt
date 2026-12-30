package io.pureg.launcher.ui.themes.glass

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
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
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.screens.LocalSettingsCategoryTabsOnTop
import io.pureg.launcher.ui.screens.LocalSettingsInlineSubpaneOpen
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGPillShape

private const val GLASS_SETTINGS_CATEGORY_DEBOUNCE_MS = 350L

private data class GlassSettingsCategoryMeta(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
)

private fun glassSettingsCategoryMeta(section: SettingsSection): GlassSettingsCategoryMeta = when (section) {
    SettingsSection.APPEARANCE -> GlassSettingsCategoryMeta(
        labelRes = R.string.settings_nav_appearance_home,
        iconRes = R.drawable.ic_palette,
    )
    SettingsSection.BACKGROUND_LOCK -> GlassSettingsCategoryMeta(
        labelRes = R.string.settings_nav_background_lock,
        iconRes = R.drawable.ic_wallpaper,
    )
    SettingsSection.WATCH_NEXT -> GlassSettingsCategoryMeta(
        labelRes = R.string.settings_nav_watch_next,
        iconRes = R.drawable.ic_play_circle,
    )
    SettingsSection.GENERAL_SYSTEM -> GlassSettingsCategoryMeta(
        labelRes = R.string.settings_nav_general_system,
        iconRes = R.drawable.ic_tune,
    )
    SettingsSection.ADVANCED_ABOUT -> GlassSettingsCategoryMeta(
        labelRes = R.string.settings_nav_advanced_about,
        iconRes = R.drawable.ic_verified_user,
    )
}

/**
 * Definições exclusivas do tema `PureG Glass` baseadas na `Ideia 2 · Cinema Espacial`,
 * sem o 3.º painel de pré-visualização: 2 painéis translúcidos flutuantes sobre o céu vivo
 * (rail de categorias à esquerda + painel largo de opções à direita), raio `26.dp`,
 * aresta especular superior de `1.dp` (omitida no Modo Ultra-Leve) e foco em
 * **White Focus Pill (`999.dp`)** com anel cristalino (`#0284C7` Dia / `#7DD3FC` Noite).
 *
 * O conteúdo das 5 categorias é o `settingsPaneContent` partilhado (`LocalSettingsCategoryTabsOnTop = false`),
 * mantendo `BACK` em 2 fases: painel direito -> rail esquerda -> Início.
 */
@Composable
internal fun GlassSettingsScreen(
    uiState: LauncherUiState,
    activeThemeLabel: String,
    editionLabel: String,
    categories: List<SettingsSection>,
    selectedCategory: SettingsSection,
    categoryFocusRequesters: Map<SettingsSection, FocusRequester>,
    topBarSettingsFocusRequester: FocusRequester?,
    activeCategoryRequester: FocusRequester,
    rightPanelFirstItemRequester: FocusRequester,
    firstDetailItemPlaced: Boolean,
    detailScrollState: ScrollState,
    onSelectCategory: (SettingsSection) -> Unit,
    onFocusCategory: (SettingsSection) -> Unit = onSelectCategory,
    onRightPanelFocusChange: (Boolean) -> Unit,
    onOpenAndroidSettings: () -> Unit = {},
    isInlineSubpaneOpen: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val androidSettingsRequester = remember { FocusRequester() }
    val railScrollState = rememberScrollState()
    val layoutDirection = LocalLayoutDirection.current
    val categoryDebouncer = rememberFocusSelectionDebouncer(
        debounceMillis = GLASS_SETTINGS_CATEGORY_DEBOUNCE_MS,
    )
    val selectedCategoryMeta = glassSettingsCategoryMeta(selectedCategory)
    val panelRadius = 26.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 27.dp),
    ) {
        val isCompactWidth = maxWidth < 760.dp
        val isCompactHeight = maxHeight < 380.dp
        val railWidth = if (isCompactWidth) 220.dp else 244.dp
        val paneGap = 16.dp

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(paneGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Painel Esquerdo — Rail de Categorias (244.dp, radius 26.dp, aresta especular 1.dp)
            // IMPORTANTE: `onRightPanelFocusChange` NÃO envolve esta rail para que 1 único BACK
            // a partir da rail esquerda saia limpo para o Início.
            GlassTvOsPanel(
                tokens = tokens,
                ultraLight = ultraLight,
                cornerRadius = panelRadius,
                modifier = Modifier
                    .width(railWidth)
                    .heightIn(max = 470.dp)
                    .fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalFadingEdges(
                            topHeight = if (railScrollState.canScrollBackward) 14.dp else 0.dp,
                            bottomHeight = if (railScrollState.canScrollForward) 18.dp else 0.dp,
                            enabled = !ultraLight,
                        )
                        .verticalScroll(railScrollState)
                        .padding(
                            horizontal = 12.dp,
                            vertical = if (isCompactHeight) 12.dp else 16.dp,
                        )
                        .focusGroup()
                        .focusProperties {
                            canFocus = !isInlineSubpaneOpen
                        },
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 8.dp),
                ) {
                    categories.forEachIndexed { index, category ->
                        val meta = glassSettingsCategoryMeta(category)
                        val isSelected = category == selectedCategory
                        val prevCatRequester = categories.getOrNull(index - 1)
                            ?.let { categoryFocusRequesters[it] }
                        val nextCatRequester = categories.getOrNull(index + 1)
                            ?.let { categoryFocusRequesters[it] }
                        var catFocused by remember(category) { mutableStateOf(false) }

                        val contentColor = when {
                            catFocused -> tokens.focusText
                            isSelected -> scheme.itemSelectedText
                            else -> tokens.textMuted
                        }

                        Surface(
                            selected = isSelected,
                            onClick = { categoryDebouncer.confirmNow { onSelectCategory(category) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .focusRequester(categoryFocusRequesters.getValue(category))
                                .onFocusChanged {
                                    catFocused = it.isFocused
                                    if (it.isFocused) onRightPanelFocusChange(false)
                                }
                                .autoSelectOnFocus(
                                    debouncer = categoryDebouncer,
                                    key = category.name,
                                    isSelected = isSelected,
                                    onSelect = {
                                        if (!isInlineSubpaneOpen) onFocusCategory(category)
                                    },
                                )
                                .focusProperties {
                                    canFocus = !isInlineSubpaneOpen
                                    up = if (isInlineSubpaneOpen) {
                                        FocusRequester.Cancel
                                    } else if (index == 0) {
                                        topBarSettingsFocusRequester ?: FocusRequester.Cancel
                                    } else {
                                        prevCatRequester ?: FocusRequester.Cancel
                                    }
                                    down = if (isInlineSubpaneOpen) {
                                        FocusRequester.Cancel
                                    } else {
                                        nextCatRequester ?: androidSettingsRequester
                                    }
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDirection,
                                        start = FocusRequester.Cancel,
                                        end = if (!isInlineSubpaneOpen && firstDetailItemPlaced) {
                                            rightPanelFirstItemRequester
                                        } else {
                                            FocusRequester.Cancel
                                        },
                                    )
                                },
                            shape = SelectableSurfaceDefaults.shape(shape = PureGPillShape),
                            colors = SelectableSurfaceDefaults.colors(
                                containerColor = Color.Transparent,
                                contentColor = tokens.textMuted,
                                selectedContainerColor = scheme.itemSelectedBg,
                                selectedContentColor = scheme.itemSelectedText,
                                focusedContainerColor = tokens.focusBg,
                                focusedContentColor = tokens.focusText,
                                focusedSelectedContainerColor = tokens.focusBg,
                                focusedSelectedContentColor = tokens.focusText,
                                pressedContainerColor = tokens.focusBg,
                                pressedContentColor = tokens.focusText,
                                pressedSelectedContainerColor = tokens.focusBg,
                                pressedSelectedContentColor = tokens.focusText,
                            ),
                            border = SelectableSurfaceDefaults.border(
                                border = Border.None,
                                selectedBorder = Border(
                                    BorderStroke(1.dp, scheme.focusRingColor.copy(alpha = 0.72f)),
                                    shape = PureGPillShape,
                                ),
                                focusedBorder = Border(
                                    BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor),
                                    shape = PureGPillShape,
                                ),
                                focusedSelectedBorder = Border(
                                    BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor),
                                    shape = PureGPillShape,
                                ),
                            ),
                            scale = SelectableSurfaceDefaults.scale(
                                focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
                                selectedScale = 1.0f,
                                focusedSelectedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
                            ),
                            glow = SelectableSurfaceDefaults.glow(
                                glow = Glow.None,
                                focusedGlow = Glow.None,
                                selectedGlow = Glow.None,
                                focusedSelectedGlow = Glow.None,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    painter = painterResource(meta.iconRes),
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(meta.labelRes),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = scheme.displayFont,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected || catFocused) FontWeight.SemiBold else FontWeight.Medium,
                                        lineHeight = 17.sp,
                                    ),
                                    color = contentColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .height(1.dp)
                            .background(tokens.border),
                    )

                    val lastCatRequester = categories.lastOrNull()?.let { categoryFocusRequesters[it] }
                    var androidFocused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = onOpenAndroidSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .focusRequester(androidSettingsRequester)
                            .onFocusChanged {
                                androidFocused = it.isFocused
                                if (it.isFocused) onRightPanelFocusChange(false)
                            }
                            .focusProperties {
                                canFocus = !isInlineSubpaneOpen
                                up = if (isInlineSubpaneOpen) {
                                    FocusRequester.Cancel
                                } else {
                                    lastCatRequester ?: FocusRequester.Cancel
                                }
                                down = FocusRequester.Cancel
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    start = FocusRequester.Cancel,
                                    end = FocusRequester.Cancel,
                                )
                            },
                        shape = ClickableSurfaceDefaults.shape(shape = PureGPillShape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = Color.Transparent,
                            contentColor = tokens.textMuted,
                            focusedContainerColor = tokens.focusBg,
                            focusedContentColor = tokens.focusText,
                            pressedContainerColor = tokens.focusBg,
                            pressedContentColor = tokens.focusText,
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border.None,
                            focusedBorder = Border(
                                BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor),
                                shape = PureGPillShape,
                            ),
                        ),
                        scale = ClickableSurfaceDefaults.scale(
                            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
                        ),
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = if (androidFocused) tokens.focusText else tokens.textMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_system_settings_title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = scheme.displayFont,
                                    fontSize = 13.sp,
                                    fontWeight = if (androidFocused) FontWeight.SemiBold else FontWeight.Medium,
                                    lineHeight = 16.sp,
                                ),
                                color = if (androidFocused) tokens.focusText else tokens.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Painel Direito — Opções (ocupa toda a largura restante, radius 26.dp, aresta especular 1.dp)
            GlassTvOsPanel(
                tokens = tokens,
                ultraLight = ultraLight,
                cornerRadius = panelRadius,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(max = 470.dp)
                    .fillMaxHeight()
                    .onFocusChanged { onRightPanelFocusChange(it.hasFocus) }
                    .focusGroup(),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isCompactWidth) 18.dp else 24.dp,
                                vertical = if (isCompactHeight) 12.dp else 16.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(selectedCategoryMeta.labelRes),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.displayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isCompactHeight) 19.sp else 22.sp,
                            ),
                            color = tokens.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "$activeThemeLabel · $editionLabel",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = scheme.bodyFont,
                                fontSize = 12.sp,
                            ),
                            color = tokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isCompactWidth) 18.dp else 24.dp)
                            .height(1.dp)
                            .background(tokens.border),
                    )

                    CompositionLocalProvider(
                        LocalSettingsCategoryTabsOnTop provides false,
                        LocalSettingsInlineSubpaneOpen provides isInlineSubpaneOpen,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalFadingEdges(
                                    topHeight = if (detailScrollState.canScrollBackward) 16.dp else 0.dp,
                                    bottomHeight = if (detailScrollState.canScrollForward) 22.dp else 0.dp,
                                    enabled = !ultraLight,
                                )
                                .verticalScroll(detailScrollState)
                                .padding(
                                    horizontal = if (isCompactWidth) 16.dp else 22.dp,
                                    vertical = 14.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            content = content,
                        )
                    }
                }
            }
        }
    }
}
