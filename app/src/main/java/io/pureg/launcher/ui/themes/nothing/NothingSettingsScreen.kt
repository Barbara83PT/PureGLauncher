package io.pureg.launcher.ui.themes.nothing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import io.pureg.launcher.ui.theme.TvFocusDefaults

private const val NOTHING_SETTINGS_CATEGORY_DEBOUNCE_MS = 140L

private fun nothingSettingsCategoryLabelRes(section: SettingsSection): Int = when (section) {
    SettingsSection.APPEARANCE -> R.string.settings_nav_appearance_home
    SettingsSection.BACKGROUND_LOCK -> R.string.settings_nav_background_lock
    SettingsSection.WATCH_NEXT -> R.string.settings_nav_watch_next
    SettingsSection.GENERAL_SYSTEM -> R.string.settings_nav_general_system
    SettingsSection.ADVANCED_ABOUT -> R.string.settings_nav_advanced_about
}

/**
 * Lote 2A — Definições exclusivas do tema **PureG Nothing** (Painel Técnico Modular,
 * Stitch `nothing_os_menu_defini_es` / `nothing_os_dia_menu_defini_es`):
 * painel único modular `12.dp` com cabeçalho técnico (`● DEFINIÇÕES // PAINEL TÉCNICO` + meta
 * Dia/Noite em mono), rail de 5 categorias com numeração `01`–`05` em letra dot-matrix
 * MAIÚSCULAS ESPAÇADAS e **marcador pontual vermelho `#D71921`** na categoria ativa, divisores
 * `1.dp` subtis, grelha *dot-matrix* `8.dp` condicional a `!ultraLightActive`, altura segura
 * `<= 470.dp` e rodapé `D-PAD ↑↓←→ · BACK`. Zero pílulas `999.dp` e zero sombras.
 *
 * O conteúdo das 5 categorias é o `settingsPaneContent` partilhado (slot único rolável):
 * trocar opções não reconstrói a árvore de categorias e o alvo de navegação
 * (`SettingsNavigationTarget`), o `BACK` em 2 estágios e o foco D-Pad nos 4 sentidos
 * permanecem 100% preservados. Só é usada quando `scheme.profile.isNothing`;
 * PureG Material (Split-View) e PureG Glass (Centro de Controlo) têm o seu layout.
 */
@Composable
internal fun NothingSettingsScreen(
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
    val tokens = rememberNothingDotTokens()
    val layoutDirection = LocalLayoutDirection.current
    val categoryDebouncer = rememberFocusSelectionDebouncer(
        debounceMillis = NOTHING_SETTINGS_CATEGORY_DEBOUNCE_MS,
    )
    val panelShape = nothingPanelShape(scheme)
    val androidSettingsRequester = remember { FocusRequester() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 27.dp),
    ) {
        val isCompactWidth = maxWidth < 760.dp
        val isCompactHeight = maxHeight < 380.dp

        // Sinal Zero (ideia3): Tabs horizontais 01–05 secas no topo (hairline #D71921 na ativa)
        // + lista única largura total (max 864.dp) + rodapé mono. Zero dot-matrix.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 470.dp)
                .fillMaxHeight()
                .clip(panelShape)
                .background(scheme.sheetSurface, panelShape)
                .border(BorderStroke(1.dp, scheme.sheetBorder), panelShape)
                .padding(
                    horizontal = if (isCompactWidth) 14.dp else 20.dp,
                    vertical = if (isCompactHeight) 10.dp else 14.dp,
                ),
        ) {
            // 1. Separadores horizontais secos 01–05 + atalho Sistema
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusProperties {
                        canFocus = !isInlineSubpaneOpen
                    }
                    .focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                categories.forEachIndexed { index, category ->
                    val isSelected = category == selectedCategory
                    val prevCategoryRequester = categories.getOrNull(index - 1)
                        ?.let { categoryFocusRequesters.getValue(it) }
                    val nextCategoryRequester = categories.getOrNull(index + 1)
                        ?.let { categoryFocusRequesters.getValue(it) }
                    var catFocused by remember(category) { mutableStateOf(false) }
                    val itemShape = nothingChipShape(scheme)

                    Surface(
                        selected = isSelected,
                        onClick = { categoryDebouncer.confirmNow { onSelectCategory(category) } },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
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
                                } else {
                                    topBarSettingsFocusRequester ?: FocusRequester.Cancel
                                }
                                down = if (!isInlineSubpaneOpen && firstDetailItemPlaced) {
                                    rightPanelFirstItemRequester
                                } else {
                                    FocusRequester.Cancel
                                }
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    start = prevCategoryRequester ?: FocusRequester.Cancel,
                                    end = nextCategoryRequester ?: androidSettingsRequester,
                                )
                            },
                        shape = SelectableSurfaceDefaults.shape(shape = itemShape),
                        colors = SelectableSurfaceDefaults.colors(
                            containerColor = scheme.surfaceContainer.copy(alpha = if (scheme.isDay) 1f else 0.45f),
                            contentColor = scheme.onSurfaceVariant,
                            selectedContainerColor = scheme.surfaceContainerHigh,
                            selectedContentColor = scheme.onSurface,
                            focusedContainerColor = tokens.focusSurface,
                            focusedContentColor = tokens.focusContent,
                            focusedSelectedContainerColor = tokens.focusSurface,
                            focusedSelectedContentColor = tokens.focusContent,
                            pressedContainerColor = tokens.focusSurface,
                            pressedContentColor = tokens.focusContent,
                            pressedSelectedContainerColor = tokens.focusSurface,
                            pressedSelectedContentColor = tokens.focusContent,
                        ),
                        border = SelectableSurfaceDefaults.border(
                            border = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = itemShape),
                            selectedBorder = Border(BorderStroke(1.dp, tokens.focusDot), shape = itemShape),
                            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, tokens.focusRing), shape = itemShape),
                            focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, tokens.focusRing), shape = itemShape),
                        ),
                        scale = SelectableSurfaceDefaults.scale(
                            focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
                            selectedScale = 1.0f,
                            focusedSelectedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "0${index + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = scheme.labelFont,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (catFocused) tokens.focusContent.copy(alpha = 0.72f) else scheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(nothingSettingsCategoryLabelRes(category)).uppercase(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = scheme.headlineFont,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.sp,
                                    ),
                                    color = when {
                                        catFocused -> tokens.focusContent
                                        isSelected -> scheme.onSurface
                                        else -> scheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            // Hairline 2.dp #D71921 sob a tab ativa
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.dp)
                                    .then(
                                        if (isSelected && !catFocused) {
                                            Modifier.background(tokens.focusDot)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                        }
                    }
                }

                val lastCatRequester = categories.lastOrNull()?.let { categoryFocusRequesters[it] }
                val androidShape = nothingChipShape(scheme)
                var androidFocused by remember { mutableStateOf(false) }
                Surface(
                    onClick = onOpenAndroidSettings,
                    modifier = Modifier
                        .heightIn(min = 42.dp)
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
                                topBarSettingsFocusRequester ?: FocusRequester.Cancel
                            }
                            down = if (!isInlineSubpaneOpen && firstDetailItemPlaced) {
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
                    shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = androidShape),
                    colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                        containerColor = scheme.surfaceContainer.copy(alpha = if (scheme.isDay) 1f else 0.45f),
                        contentColor = scheme.onSurfaceVariant,
                        focusedContainerColor = tokens.focusSurface,
                        focusedContentColor = tokens.focusContent,
                        pressedContainerColor = tokens.focusSurface,
                        pressedContentColor = tokens.focusContent,
                    ),
                    border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = androidShape),
                        focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, tokens.focusRing), shape = androidShape),
                    ),
                    scale = TvFocusDefaults.cardScale(isListRow = true),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "06",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = scheme.labelFont,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (androidFocused) tokens.focusContent else scheme.onSurfaceVariant,
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = stringResource(R.string.settings_system_settings_title),
                            tint = if (androidFocused) tokens.focusContent else scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .height(1.dp)
                    .background(scheme.dividerSubtle),
            )

            // 2. Lista única largura total (slot rolável partilhado)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onFocusChanged { onRightPanelFocusChange(it.hasFocus) }
                    .focusGroup()
                    .verticalFadingEdges(
                        topHeight = if (detailScrollState.canScrollBackward) 16.dp else 0.dp,
                        bottomHeight = if (detailScrollState.canScrollForward) 22.dp else 0.dp,
                        enabled = !ultraLight,
                    )
                    .verticalScroll(detailScrollState)
                    .padding(horizontal = 6.dp, vertical = if (isCompactHeight) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )

            // Rodapé técnico
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(1.dp)
                    .background(scheme.dividerSubtle),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NothingMonoLabel(
                    text = stringResource(R.string.nothing_settings_footer_nav),
                    color = scheme.onSurfaceVariant,
                    fontSizeSp = 10,
                )
                Box(modifier = Modifier.weight(1f))
                NothingMonoLabel(
                    text = stringResource(R.string.nothing_settings_footer_back),
                    color = scheme.onSurfaceVariant,
                    fontSizeSp = 10,
                )
            }
        }
    }
}
