package io.pureg.launcher.ui.themes.material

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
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
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

private const val MATERIAL_SETTINGS_CATEGORY_DEBOUNCE_MS = 350L

private data class MaterialSettingsCategoryMeta(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
)

private fun materialCategoryMeta(section: SettingsSection): MaterialSettingsCategoryMeta = when (section) {
    SettingsSection.APPEARANCE -> MaterialSettingsCategoryMeta(
        labelRes = R.string.settings_nav_appearance_home,
        iconRes = R.drawable.ic_palette,
    )
    SettingsSection.BACKGROUND_LOCK -> MaterialSettingsCategoryMeta(
        labelRes = R.string.settings_nav_background_lock,
        iconRes = R.drawable.ic_wallpaper,
    )
    SettingsSection.WATCH_NEXT -> MaterialSettingsCategoryMeta(
        labelRes = R.string.settings_nav_watch_next,
        iconRes = R.drawable.ic_play_circle,
    )
    SettingsSection.GENERAL_SYSTEM -> MaterialSettingsCategoryMeta(
        labelRes = R.string.settings_nav_general_system,
        iconRes = R.drawable.ic_tune,
    )
    SettingsSection.ADVANCED_ABOUT -> MaterialSettingsCategoryMeta(
        labelRes = R.string.settings_nav_advanced_about,
        iconRes = R.drawable.ic_verified_user,
    )
}

/**
 * Lote 2A — Definições Material em Split-View Android TV clássico:
 * coluna fixa de 5 categorias à esquerda + painel tonal limpo à direita.
 *
 * A árvore das categorias é criada uma única vez e o painel de detalhe é apenas
 * um slot rolável: trocar uma opção não reconstrói a lista de categorias.
 * Altura segura máxima 470dp; foco D-Pad nos 4 sentidos, com CIMA no 1.º item
 * a devolver o foco à TopBar e ESQUERDA a regressar à categoria ativa.
 */
@Composable
fun MaterialSettingsSplitView(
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
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val layoutDirection = LocalLayoutDirection.current
    val categoryDebouncer = rememberFocusSelectionDebouncer(
        debounceMillis = MATERIAL_SETTINGS_CATEGORY_DEBOUNCE_MS,
    )
    val androidSettingsRequester = remember { FocusRequester() }
    val panelShape = RoundedCornerShape(24.dp)
    val selectedCategoryMeta = materialCategoryMeta(selectedCategory)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 27.dp),
    ) {
        val isCompactWidth = maxWidth < 760.dp
        val isCompactHeight = maxHeight < 380.dp
        val railWidth = if (isCompactWidth) 188.dp else 272.dp
        val paneGap = if (isCompactWidth) 12.dp else 20.dp
        val railScrollState = androidx.compose.foundation.rememberScrollState()

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(paneGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Coluna fixa de categorias (sem bordas inativas).
            Column(
                modifier = Modifier
                    .width(railWidth)
                    .heightIn(max = 470.dp)
                    .fillMaxHeight()
                    .clip(panelShape)
                    .background(scheme.sheetSurface, panelShape)
                    .verticalFadingEdges(
                        topHeight = if (railScrollState.canScrollBackward) 14.dp else 0.dp,
                        bottomHeight = if (railScrollState.canScrollForward) 18.dp else 0.dp,
                        enabled = !ultraLight,
                    )
                    .verticalScroll(railScrollState)
                    .padding(horizontal = 10.dp, vertical = if (isCompactHeight) 10.dp else 14.dp)
                    .focusProperties {
                        canFocus = !isInlineSubpaneOpen
                    }
                    .focusGroup(),
                verticalArrangement = Arrangement.spacedBy(
                    if (isCompactHeight) 4.dp else 6.dp,
                    if (railScrollState.maxValue > 0) Alignment.Top else Alignment.CenterVertically,
                ),
            ) {
                categories.forEachIndexed { index, category ->
                    val meta = materialCategoryMeta(category)
                    val isSelected = category == selectedCategory
                    val prevRequester = categories.getOrNull(index - 1)
                        ?.let { categoryFocusRequesters[it] }
                    val nextRequester = categories.getOrNull(index + 1)
                        ?.let { categoryFocusRequesters[it] }
                    val rowShape = RoundedCornerShape(scheme.cardRadius)
                    var catFocused by remember(category) { mutableStateOf(false) }
                    val isSelectedInk = when {
                        catFocused -> scheme.itemFocusedText
                        isSelected -> scheme.primary
                        else -> scheme.onSurfaceVariant
                    }
                    val isSelectedText = when {
                        catFocused -> scheme.itemFocusedText
                        isSelected -> scheme.onSurface
                        else -> scheme.onSurfaceVariant
                    }

                    Surface(
                        selected = isSelected,
                        onClick = { categoryDebouncer.confirmNow { onSelectCategory(category) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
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
                                    prevRequester ?: FocusRequester.Cancel
                                }
                                down = if (isInlineSubpaneOpen) {
                                    FocusRequester.Cancel
                                } else {
                                    nextRequester ?: androidSettingsRequester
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
                        shape = SelectableSurfaceDefaults.shape(shape = rowShape),
                        colors = SelectableSurfaceDefaults.colors(
                            containerColor = Color.Transparent,
                            contentColor = scheme.onSurfaceVariant,
                            selectedContainerColor = scheme.surfaceContainer,
                            selectedContentColor = scheme.onSurface,
                            focusedContainerColor = scheme.itemFocusedBg,
                            focusedContentColor = scheme.itemFocusedText,
                            focusedSelectedContainerColor = scheme.itemFocusedBg,
                            focusedSelectedContentColor = scheme.itemFocusedText,
                            pressedContainerColor = scheme.itemFocusedBg,
                            pressedContentColor = scheme.itemFocusedText,
                            pressedSelectedContainerColor = scheme.itemFocusedBg,
                            pressedSelectedContentColor = scheme.itemFocusedText,
                        ),
                        border = SelectableSurfaceDefaults.border(
                            border = Border.None,
                            selectedBorder = Border.None,
                            focusedBorder = Border(
                                BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                                shape = rowShape,
                            ),
                            focusedSelectedBorder = Border(
                                BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                                shape = rowShape,
                            ),
                        ),
                        scale = SelectableSurfaceDefaults.scale(
                            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
                            selectedScale = 1.0f,
                            focusedSelectedScale = if (ultraLight) 1.0f else scheme.focusScale,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                painter = painterResource(meta.iconRes),
                                contentDescription = null,
                                tint = isSelectedInk,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(meta.labelRes),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = if (isSelected || catFocused) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 16.sp,
                                ),
                                color = isSelectedText,
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                val lastCatRequester = categories.lastOrNull()?.let { categoryFocusRequesters[it] }
                val androidShape = RoundedCornerShape(scheme.cardRadius)
                var androidFocused by remember { mutableStateOf(false) }
                Surface(
                    onClick = onOpenAndroidSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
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
                    shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = androidShape),
                    colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                        containerColor = Color.Transparent,
                        contentColor = scheme.onSurfaceVariant,
                        focusedContainerColor = scheme.itemFocusedBg,
                        focusedContentColor = scheme.itemFocusedText,
                        pressedContainerColor = scheme.itemFocusedBg,
                        pressedContentColor = scheme.itemFocusedText,
                    ),
                    border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                        border = Border.None,
                        focusedBorder = Border(
                            BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                            shape = androidShape,
                        ),
                    ),
                    scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(
                        focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = if (androidFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(io.pureg.launcher.R.string.settings_system_settings_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = if (androidFocused) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 16.sp,
                            ),
                            color = if (androidFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Visible,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Painel tonal direito com cabeçalho + scroll; sem cartões aninhados.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(max = 470.dp)
                    .fillMaxHeight()
                    .clip(panelShape)
                    .background(scheme.sheetSurface, panelShape)
                    .onFocusChanged { onRightPanelFocusChange(it.hasFocus) }
                    .focusGroup(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isCompactWidth) 16.dp else 24.dp,
                            vertical = if (isCompactHeight) 10.dp else 18.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(selectedCategoryMeta.labelRes),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompactHeight) 20.sp else 26.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.dividerSubtle),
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
