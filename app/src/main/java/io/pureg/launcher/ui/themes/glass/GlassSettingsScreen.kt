package io.pureg.launcher.ui.themes.glass

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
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
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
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
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGPillShape

private const val GLASS_SETTINGS_CATEGORY_DEBOUNCE_MS = 140L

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
 * Lote 2A — Definições exclusivas do tema `PureG Glass` (Centro de Controlo tvOS):
 * Home viva não-focável à esquerda (preview instantâneo ao alternar tema/Dia-Noite),
 * painel flutuante de vidro com as 5 categorias em pílulas `999.dp` e painel de
 * detalhes à direita (raio `22.dp`, altura segura `<= 470.dp`, brilho especular
 * superior `1.dp` omitido no Modo Ultra-Leve), com margem exterior visível.
 *
 * O conteúdo das 5 categorias é o `settingsPaneContent` partilhado (slot único
 * rolável): trocar opções não reconstrói a árvore de categorias e o escudo de
 * foco do tema (parque/restauro) mantém-se intacto. Só é usada quando
 * `scheme.profile.isGlass`; Material (Split-View) e Nothing têm o seu layout.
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
    val layoutDirection = LocalLayoutDirection.current
    val categoryDebouncer = rememberFocusSelectionDebouncer(
        debounceMillis = GLASS_SETTINGS_CATEGORY_DEBOUNCE_MS,
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 27.dp),
    ) {
        val isCompactWidth = maxWidth < 760.dp
        val isCompactHeight = maxHeight < 380.dp
        val drawerWidth = if (isInlineSubpaneOpen) {
            if (isCompactWidth) 480.dp.coerceAtMost((maxWidth - 120.dp).coerceAtLeast(340.dp)) else 500.dp
        } else {
            if (isCompactWidth) 340.dp else 410.dp
        }

        // Glass (ideia3 · Vidro Puro — Painel Lateral Control Center):
        // ~58% do céu vivo livre à esquerda com título/contexto sutil + folha lateral direita
        // (radius 28.dp) com tabs pill compactas no topo e lista vertical limpa abaixo.
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // Lado esquerdo livre: apenas rótulo contextual leve em baixo para manter o céu/astro descobertos.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(glassSettingsCategoryMeta(selectedCategory).labelRes),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = scheme.displayFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 28.sp,
                        shadow = scheme.wallpaperTextShadow,
                    ),
                    color = tokens.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$activeThemeLabel · $editionLabel",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        shadow = scheme.wallpaperTextShadow,
                    ),
                    color = tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Folha lateral direita Control Center (radius 28.dp)
            GlassTvOsPanel(
                tokens = tokens,
                ultraLight = ultraLight,
                cornerRadius = 28.dp,
                modifier = Modifier
                    .width(drawerWidth)
                    .heightIn(max = 470.dp)
                    .fillMaxHeight()
                    .onFocusChanged { onRightPanelFocusChange(it.hasFocus) }
                    .focusGroup(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = if (isCompactHeight) 10.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Tabs pill compactas no topo da folha
                    androidx.compose.foundation.lazy.LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusProperties {
                                canFocus = !isInlineSubpaneOpen
                            },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(categories.size) { index ->
                            val category = categories[index]
                            val meta = glassSettingsCategoryMeta(category)
                            val isSelected = category == selectedCategory
                            val prevCatRequester = categories.getOrNull(index - 1)
                                ?.let { categoryFocusRequesters[it] }
                            val nextCatRequester = categories.getOrNull(index + 1)
                                ?.let { categoryFocusRequesters[it] }
                            var catFocused by remember(category) { mutableStateOf(false) }

                            Surface(
                                selected = isSelected,
                                onClick = { onSelectCategory(category) },
                                modifier = Modifier
                                    .focusRequester(categoryFocusRequesters.getValue(category))
                                    .onFocusChanged { catFocused = it.isFocused }
                                    .autoSelectOnFocus(
                                        debouncer = categoryDebouncer,
                                        key = category.name,
                                        isSelected = isSelected,
                                        onSelect = { onFocusCategory(category) },
                                    )
                                    .focusProperties {
                                        up = topBarSettingsFocusRequester ?: FocusRequester.Cancel
                                        down = if (firstDetailItemPlaced) {
                                            rightPanelFirstItemRequester
                                        } else {
                                            FocusRequester.Cancel
                                        }
                                        applyHorizontalFocus(
                                            layoutDirection = layoutDirection,
                                            start = prevCatRequester ?: FocusRequester.Cancel,
                                            end = nextCatRequester ?: androidSettingsRequester,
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
                                ),
                                border = SelectableSurfaceDefaults.border(
                                    border = Border(BorderStroke(1.dp, tokens.border), shape = PureGPillShape),
                                    selectedBorder = Border(BorderStroke(1.dp, scheme.focusRingColor.copy(alpha = 0.6f)), shape = PureGPillShape),
                                    focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = PureGPillShape),
                                    focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = PureGPillShape),
                                ),
                                scale = SelectableSurfaceDefaults.scale(
                                    focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(meta.iconRes),
                                        contentDescription = null,
                                        tint = if (catFocused) tokens.focusText else if (isSelected) scheme.itemSelectedText else tokens.textMuted,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = stringResource(meta.labelRes),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = scheme.headlineFont,
                                            fontWeight = if (isSelected || catFocused) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (catFocused) tokens.focusText else if (isSelected) scheme.itemSelectedText else tokens.textMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        item {
                            val lastCatRequester = categories.lastOrNull()?.let { categoryFocusRequesters[it] }
                            var androidFocused by remember { mutableStateOf(false) }
                            Surface(
                                onClick = onOpenAndroidSettings,
                                modifier = Modifier
                                    .focusRequester(androidSettingsRequester)
                                    .onFocusChanged { androidFocused = it.isFocused }
                                    .focusProperties {
                                        up = topBarSettingsFocusRequester ?: FocusRequester.Cancel
                                        down = if (firstDetailItemPlaced) {
                                            rightPanelFirstItemRequester
                                        } else {
                                            FocusRequester.Cancel
                                        }
                                        applyHorizontalFocus(
                                            layoutDirection = layoutDirection,
                                            start = lastCatRequester ?: FocusRequester.Cancel,
                                            end = FocusRequester.Cancel,
                                        )
                                    },
                                shape = ClickableSurfaceDefaults.shape(shape = PureGPillShape),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = Color.Transparent,
                                    contentColor = tokens.textMuted,
                                    focusedContainerColor = tokens.focusBg,
                                    focusedContentColor = tokens.focusText,
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(BorderStroke(1.dp, tokens.border), shape = PureGPillShape),
                                    focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = PureGPillShape),
                                ),
                                scale = ClickableSurfaceDefaults.scale(
                                    focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(io.pureg.launcher.R.string.settings_system_settings_title),
                                    tint = if (androidFocused) tokens.focusText else tokens.textMuted,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                        .size(16.dp),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(1.dp)
                            .background(tokens.border),
                    )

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
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = content,
                    )
                }
            }
        }
    }
}
