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
        val railWidth = if (isCompactWidth) 184.dp else 264.dp
        val paneGap = if (isCompactWidth) 10.dp else 14.dp
        val railScrollState = androidx.compose.foundation.rememberScrollState()

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(paneGap),
            verticalAlignment = Alignment.Top,
        ) {
            // 1. Painel flutuante de categorias (pílulas tvOS 999.dp; adaptativo em 720p)
            Column(
                modifier = Modifier
                    .width(railWidth)
                    .heightIn(max = 470.dp)
                    .fillMaxHeight()
                    .glassTvOsSurface(
                        tokens = tokens,
                        cornerRadius = GlassTvOsDimensions.cardRadius,
                        ultraLight = ultraLight,
                    )
                    .verticalFadingEdges(
                        topHeight = if (railScrollState.canScrollBackward) 14.dp else 0.dp,
                        bottomHeight = if (railScrollState.canScrollForward) 18.dp else 0.dp,
                        enabled = !ultraLight,
                    )
                    .verticalScroll(railScrollState)
                    .padding(horizontal = 10.dp, vertical = if (isCompactHeight) 10.dp else 14.dp)
                    .focusGroup(),
                verticalArrangement = Arrangement.spacedBy(
                    if (isCompactHeight) 4.dp else 6.dp,
                    if (railScrollState.maxValue > 0) Alignment.Top else Alignment.CenterVertically,
                ),
            ) {
                categories.forEachIndexed { index, category ->
                    val meta = glassSettingsCategoryMeta(category)
                    val isSelected = category == selectedCategory
                    val prevCatRequester = categories.getOrNull(index - 1)
                        ?.let { categoryFocusRequesters[it] }
                    val nextCatRequester = categories.getOrNull(index + 1)
                        ?.let { categoryFocusRequesters[it] }
                    var catFocused by remember(category) { mutableStateOf(false) }

                    val inactiveRailInk = if (scheme.isDay) tokens.text else tokens.text.copy(alpha = 0.90f)

                    Surface(
                        selected = isSelected,
                        onClick = { onSelectCategory(category) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(categoryFocusRequesters.getValue(category))
                            .onFocusChanged { catFocused = it.isFocused }
                            .autoSelectOnFocus(
                                debouncer = categoryDebouncer,
                                key = category.name,
                                isSelected = isSelected,
                                onSelect = { onFocusCategory(category) },
                            )
                            .focusProperties {
                                up = if (index == 0 && topBarSettingsFocusRequester != null) {
                                    topBarSettingsFocusRequester
                                } else {
                                    prevCatRequester ?: FocusRequester.Cancel
                                }
                                down = nextCatRequester ?: androidSettingsRequester
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    start = FocusRequester.Cancel,
                                    end = if (firstDetailItemPlaced) {
                                        rightPanelFirstItemRequester
                                    } else {
                                        FocusRequester.Cancel
                                    },
                                )
                            },
                        shape = SelectableSurfaceDefaults.shape(shape = PureGPillShape),
                        colors = SelectableSurfaceDefaults.colors(
                            containerColor = Color.Transparent,
                            contentColor = inactiveRailInk,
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
                            selectedBorder = Border(BorderStroke(1.dp, scheme.focusRingColor.copy(alpha = 0.45f)), shape = PureGPillShape),
                            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = PureGPillShape),
                            focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = PureGPillShape),
                        ),
                        scale = SelectableSurfaceDefaults.scale(
                            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
                            selectedScale = 1.0f,
                            focusedSelectedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val ink = when {
                                catFocused -> tokens.focusText
                                isSelected -> scheme.itemSelectedText
                                else -> inactiveRailInk
                            }
                            Icon(
                                painter = painterResource(meta.iconRes),
                                contentDescription = null,
                                tint = ink,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(meta.labelRes),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = if (isSelected || catFocused) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                ),
                                color = ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                val lastCatRequester = categories.lastOrNull()?.let { categoryFocusRequesters[it] }
                var androidFocused by remember { mutableStateOf(false) }
                val androidInactiveInk = if (scheme.isDay) tokens.text else tokens.text.copy(alpha = 0.90f)
                Surface(
                    onClick = onOpenAndroidSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(androidSettingsRequester)
                        .onFocusChanged { androidFocused = it.isFocused }
                        .focusProperties {
                            up = lastCatRequester ?: FocusRequester.Cancel
                            down = FocusRequester.Cancel
                            applyHorizontalFocus(
                                layoutDirection = layoutDirection,
                                start = FocusRequester.Cancel,
                                end = FocusRequester.Cancel,
                            )
                        },
                    shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = PureGPillShape),
                    colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                        containerColor = Color.Transparent,
                        contentColor = androidInactiveInk,
                        focusedContainerColor = tokens.focusBg,
                        focusedContentColor = tokens.focusText,
                        pressedContainerColor = tokens.focusBg,
                        pressedContentColor = tokens.focusText,
                    ),
                    border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                        border = Border.None,
                        focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = PureGPillShape),
                    ),
                    scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(
                        focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val androidInk = if (androidFocused) tokens.focusText else androidInactiveInk
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = androidInk,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(io.pureg.launcher.R.string.settings_system_settings_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = if (androidFocused) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 14.sp,
                            ),
                            color = androidInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 3. Painel flutuante de detalhes à direita (<= 470.dp, margem exterior visível)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                GlassTvOsPanel(
                    tokens = tokens,
                    ultraLight = ultraLight,
                    cornerRadius = GlassTvOsDimensions.cardRadius,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 470.dp)
                        .fillMaxHeight()
                        .onFocusChanged { onRightPanelFocusChange(it.hasFocus) }
                        .focusGroup(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(
                                vertical = if (isCompactHeight) 10.dp else 16.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp),
                    ) {
                        Text(
                            text = stringResource(glassSettingsCategoryMeta(selectedCategory).labelRes),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isCompactHeight) 20.sp else 24.sp,
                            ),
                            color = tokens.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(
                                horizontal = if (isCompactWidth) 16.dp else 24.dp,
                            ),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isCompactWidth) 16.dp else 24.dp)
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
                                .padding(
                                    horizontal = if (isCompactWidth) 12.dp else 20.dp,
                                    vertical = 16.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            content = content,
                        )
                    }
                }
            }
        }
    }
}
