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
        val railWidth = if (isCompactWidth) 180.dp else 272.dp
        val railScrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 470.dp)
                .fillMaxHeight()
                .clip(panelShape)
                .background(scheme.sheetSurface, panelShape)
                .border(BorderStroke(1.dp, scheme.sheetBorder), panelShape)
                .then(
                    Modifier.nothingPanelDotGrid(
                        ultraLightActive = ultraLight,
                        dotColor = scheme.onSurface.copy(alpha = 0.06f),
                    ),
                )
                .padding(
                    horizontal = if (isCompactWidth) 12.dp else 16.dp,
                    vertical = if (isCompactHeight) 10.dp else 14.dp,
                ),
        ) {
            // Cabeçalho técnico: ponto cirúrgico + título dot-matrix + meta Dia/Noite em mono
            NothingSectionHeader(
                title = stringResource(R.string.nothing_settings_header),
                titleSp = 18,
                endContent = {
                    NothingMonoLabel(
                        text = stringResource(
                            if (scheme.isDay) {
                                R.string.nothing_settings_meta_day
                            } else {
                                R.string.nothing_settings_meta_night
                            },
                        ),
                        fontSizeSp = 10,
                    )
                },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .height(1.dp)
                    .background(scheme.dividerSubtle),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 8.dp else 12.dp),
            ) {
                // 1. Rail técnico de categorias numeradas 01–06
                Column(
                    modifier = Modifier
                        .width(railWidth)
                        .fillMaxHeight()
                        .verticalFadingEdges(
                            topHeight = if (railScrollState.canScrollBackward) 14.dp else 0.dp,
                            bottomHeight = if (railScrollState.canScrollForward) 18.dp else 0.dp,
                            enabled = !ultraLight,
                        )
                        .verticalScroll(railScrollState)
                        .padding(horizontal = 8.dp, vertical = if (isCompactHeight) 8.dp else 14.dp)
                        .focusGroup(),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 5.dp),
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
                            onClick = { onSelectCategory(category) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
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
                                        prevCategoryRequester ?: FocusRequester.Cancel
                                    }
                                    down = nextCategoryRequester ?: androidSettingsRequester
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
                            shape = SelectableSurfaceDefaults.shape(shape = itemShape),
                            colors = SelectableSurfaceDefaults.colors(
                                containerColor = scheme.surfaceContainer.copy(
                                    alpha = if (scheme.isDay) 1f else 0.55f,
                                ),
                                contentColor = scheme.onSurface,
                                selectedContainerColor = scheme.itemSelectedBg,
                                selectedContentColor = scheme.itemSelectedText,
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
                                border = if (scheme.isDay) {
                                    Border(BorderStroke(1.dp, scheme.surfaceContainerHigh), shape = itemShape)
                                } else {
                                    Border.None
                                },
                                selectedBorder = Border(
                                    border = BorderStroke(1.dp, tokens.focusDot),
                                    shape = itemShape,
                                ),
                                focusedBorder = Border(
                                    border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                                    shape = itemShape,
                                ),
                                focusedSelectedBorder = Border(
                                    border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                                    shape = itemShape,
                                ),
                            ),
                            scale = SelectableSurfaceDefaults.scale(
                                focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
                                selectedScale = 1.0f,
                                focusedSelectedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "0${index + 1}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = scheme.displayFont,
                                        fontSize = 15.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                    ),
                                    color = when {
                                        catFocused -> tokens.focusContent
                                        isSelected -> scheme.itemSelectedText
                                        else -> scheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = stringResource(
                                        nothingSettingsCategoryLabelRes(category),
                                    ).uppercase(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = scheme.headlineFont,
                                        fontSize = 14.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp,
                                    ),
                                    color = when {
                                        catFocused -> tokens.focusContent
                                        isSelected -> scheme.itemSelectedText
                                        else -> scheme.onSurface
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isSelected || catFocused) {
                                    DotIndicator(color = tokens.focusDot, sizeDp = 6.dp)
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_chevron_right),
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    val lastCatRequester = categories.lastOrNull()?.let { categoryFocusRequesters[it] }
                    val androidShape = nothingChipShape(scheme)
                    var androidFocused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = onOpenAndroidSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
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
                        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = androidShape),
                        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                            containerColor = scheme.surfaceContainer.copy(alpha = if (scheme.isDay) 1f else 0.55f),
                            contentColor = scheme.onSurface,
                            focusedContainerColor = tokens.focusSurface,
                            focusedContentColor = tokens.focusContent,
                            pressedContainerColor = tokens.focusSurface,
                            pressedContentColor = tokens.focusContent,
                        ),
                        border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                            border = if (scheme.isDay) {
                                Border(BorderStroke(1.dp, scheme.surfaceContainerHigh), shape = androidShape)
                            } else {
                                Border.None
                            },
                            focusedBorder = Border(
                                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                                shape = androidShape,
                            ),
                        ),
                        scale = TvFocusDefaults.cardScale(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "0${categories.size + 1}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.displayFont,
                                    fontSize = 15.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                                color = if (androidFocused) tokens.focusContent else scheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(io.pureg.launcher.R.string.settings_system_settings_title).uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = if (androidFocused) tokens.focusContent else scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (androidFocused) {
                                DotIndicator(color = tokens.focusDot, sizeDp = 6.dp)
                            }
                        }
                    }
                }

                // Divisor técnico vertical `1.dp` entre rail e painel de detalhe
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(scheme.dividerSubtle),
                )

                // 2. Painel de detalhe modular: slot único rolável com o conteúdo partilhado
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onFocusChanged { onRightPanelFocusChange(it.hasFocus) }
                        .focusGroup()
                        .verticalFadingEdges(
                            topHeight = if (detailScrollState.canScrollBackward) 16.dp else 0.dp,
                            bottomHeight = if (detailScrollState.canScrollForward) 22.dp else 0.dp,
                            enabled = !ultraLight,
                        )
                        .verticalScroll(detailScrollState)
                        .padding(horizontal = 8.dp, vertical = if (isCompactHeight) 12.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content,
                )
            }

            // Rodapé técnico: D-PAD ↑↓←→ navegar categorias · BACK voltar às categorias
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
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
