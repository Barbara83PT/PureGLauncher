package io.pureg.launcher.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.personalmessage.PersonalMessageUiState
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.SettingsChipSelectorRow
import io.pureg.launcher.ui.screens.SettingsGlassVariantSelectorRow
import io.pureg.launcher.ui.screens.SettingsMaterialVariantSelectorRow
import io.pureg.launcher.ui.screens.SettingsNothingVariantSelectorRow
import io.pureg.launcher.ui.screens.SettingsAccentPaletteRow
import io.pureg.launcher.ui.screens.SettingsSectionGroup
import io.pureg.launcher.ui.screens.SettingsToggleCard
import io.pureg.launcher.ui.screens.settingsRightPanelItemFocus
import io.pureg.launcher.ui.theme.ExpressiveAccentPalette
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.GlyphAccentPalette
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.NothingVariant
import io.pureg.launcher.ui.theme.PrismaAccentPalette
import io.pureg.launcher.ui.theme.PureGDesignProfile

/**
 * Painel modular **Aparência & Ecrã Inicial** com esqueleto único para todos os 9 perfis visuais
 * (sem reconstrução da árvore ao trocar de família/variante/paleta/modo).
 */
@Composable
internal fun AppearanceSettingsPane(
    uiState: LauncherUiState,
    personalMessageState: PersonalMessageUiState,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    onFirstItemPlaced: () -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onMaterialVariantChange: (MaterialVariant) -> Unit,
    onNothingVariantChange: (NothingVariant) -> Unit,
    onNothingDotDensityChange: (NothingDotDensity) -> Unit,
    onNothingDotMatrixClockEnabled: (Boolean) -> Unit,
    onNothingMonoDirectInversion: (Boolean) -> Unit,
    onLiquidGlassVariantChange: (LiquidGlassVariant) -> Unit,
    onGlassDayNightModeChange: (GlassDayNightMode) -> Unit,
    onExpressiveAccentPaletteChange: (ExpressiveAccentPalette) -> Unit,
    onPrismaAccentPaletteChange: (PrismaAccentPalette) -> Unit,
    onGlyphAccentPaletteChange: (GlyphAccentPalette) -> Unit,
    onAppIconShapeChange: (AppIconShape) -> Unit,
    onAppIconSizeChange: (AppIconSize) -> Unit,
    onDominantIconAccentEnabled: (Boolean) -> Unit,
    onShowWidgetsTab: (Boolean) -> Unit,
    onMediaIslandEnabled: (Boolean) -> Unit,
    onTopBarVpnBadgeEnabled: (Boolean) -> Unit,
    onPersonalMessageEnabledToggle: (Boolean) -> Unit,
    onOpenPersonalMessageUrlDialog: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val designProfile = scheme.profile
    val dummyFirstRequester = remember { FocusRequester() }

    // 1. Família do Tema (primeiro elemento da secção — sobe para categoria ativa)
    SettingsSectionGroup(
        title = stringResource(R.string.settings_menu_theme_title),
        showTopDivider = false,
    ) {
        SettingsChipSelectorRow(
            title = null,
            options = MenuThemeMode.entries,
            selectedOption = uiState.menuThemeMode,
            keySelector = { it.storedValue },
            labelProvider = { mode ->
                when (mode) {
                    MenuThemeMode.GOOGLE_TV -> stringResource(R.string.settings_family_material_short)
                    MenuThemeMode.LIQUID_GLASS -> stringResource(R.string.settings_family_glass_short)
                    MenuThemeMode.NOTHING_OS -> stringResource(R.string.settings_family_nothing_short)
                }
            },
            onSelect = onMenuThemeModeChange,
            isFirstRow = true,
            isLastRow = false,
            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
            activeCategoryRequester = activeCategoryRequester,
            onFirstItemPlaced = onFirstItemPlaced,
            segmented = true,
        )

        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            when (uiState.menuThemeMode) {
                MenuThemeMode.GOOGLE_TV -> {
                    SettingsMaterialVariantSelectorRow(
                        title = stringResource(R.string.settings_material_variant_title),
                        selectedVariant = uiState.materialVariant,
                        onSelect = onMaterialVariantChange,
                        isFirstRow = false,
                        isLastRow = false,
                        rightPanelFirstItemRequester = dummyFirstRequester,
                        activeCategoryRequester = activeCategoryRequester,
                    )
                    if (uiState.materialVariant == MaterialVariant.EXPRESSIVE) {
                        SettingsAccentPaletteRow(
                            title = null,
                            options = ExpressiveAccentPalette.entries,
                            selectedOption = uiState.expressiveAccentPalette,
                            keySelector = { it.storedValue },
                            labelProvider = { palette ->
                                when (palette) {
                                    ExpressiveAccentPalette.PUREG ->
                                        stringResource(R.string.settings_expressive_palette_pureg)
                                    ExpressiveAccentPalette.GLACIAL ->
                                        stringResource(R.string.settings_expressive_palette_glacial)
                                    ExpressiveAccentPalette.CORAL ->
                                        stringResource(R.string.settings_expressive_palette_coral)
                                }
                            },
                            swatchColors = { palette ->
                                if (scheme.isDay) {
                                    listOf(palette.dayPrimary, palette.daySecondary, palette.dayTertiary)
                                } else {
                                    listOf(palette.nightPrimary, palette.nightSecondary, palette.nightTertiary)
                                }
                            },
                            onSelect = onExpressiveAccentPaletteChange,
                            isFirstRow = false,
                            isLastRow = false,
                            rightPanelFirstItemRequester = dummyFirstRequester,
                            activeCategoryRequester = activeCategoryRequester,
                        )
                    }
                }

                MenuThemeMode.LIQUID_GLASS -> {
                    SettingsGlassVariantSelectorRow(
                        title = stringResource(R.string.settings_variant_short_title),
                        selectedVariant = uiState.liquidGlassVariant,
                        onSelect = onLiquidGlassVariantChange,
                        isFirstRow = false,
                        isLastRow = false,
                        rightPanelFirstItemRequester = dummyFirstRequester,
                        activeCategoryRequester = activeCategoryRequester,
                    )
                    if (uiState.liquidGlassVariant == LiquidGlassVariant.OBSIDIAN_ORIGINAL) {
                        SettingsAccentPaletteRow(
                            title = null,
                            options = PrismaAccentPalette.entries,
                            selectedOption = uiState.prismaAccentPalette,
                            keySelector = { it.storedValue },
                            labelProvider = { palette ->
                                when (palette) {
                                    PrismaAccentPalette.AURORA_PG ->
                                        stringResource(R.string.settings_prisma_palette_aurora)
                                    PrismaAccentPalette.ESMERALDA ->
                                        stringResource(R.string.settings_prisma_palette_esmeralda)
                                    PrismaAccentPalette.OCASO ->
                                        stringResource(R.string.settings_prisma_palette_ocaso)
                                }
                            },
                            swatchColors = { palette ->
                                if (scheme.isDay) {
                                    listOf(palette.dayPrimary, palette.daySecondary, palette.dayTertiary)
                                } else {
                                    listOf(palette.nightPrimary, palette.nightSecondary, palette.nightTertiary)
                                }
                            },
                            onSelect = onPrismaAccentPaletteChange,
                            isFirstRow = false,
                            isLastRow = false,
                            rightPanelFirstItemRequester = dummyFirstRequester,
                            activeCategoryRequester = activeCategoryRequester,
                        )
                    }
                }

                MenuThemeMode.NOTHING_OS -> {
                    SettingsNothingVariantSelectorRow(
                        title = stringResource(R.string.settings_shelf_variant_nothing_title),
                        selectedVariant = uiState.nothingVariant,
                        onSelect = onNothingVariantChange,
                        isFirstRow = false,
                        isLastRow = false,
                        rightPanelFirstItemRequester = dummyFirstRequester,
                        activeCategoryRequester = activeCategoryRequester,
                    )
                    if (uiState.nothingVariant == NothingVariant.GLYPH) {
                        SettingsAccentPaletteRow(
                            title = null,
                            options = GlyphAccentPalette.entries,
                            selectedOption = uiState.glyphAccentPalette,
                            keySelector = { it.storedValue },
                            labelProvider = { palette ->
                                when (palette) {
                                    GlyphAccentPalette.CLASSICO ->
                                        stringResource(R.string.settings_glyph_palette_classico)
                                    GlyphAccentPalette.CIANO_PUREG ->
                                        stringResource(R.string.settings_glyph_palette_ciano)
                                    GlyphAccentPalette.CARMESIM ->
                                        stringResource(R.string.settings_glyph_palette_carmesim)
                                }
                            },
                            swatchColors = { palette ->
                                if (scheme.isDay) {
                                    listOf(palette.dayPrimary, palette.dayAccent)
                                } else {
                                    listOf(palette.nightPrimary, palette.nightAccent)
                                }
                            },
                            onSelect = onGlyphAccentPaletteChange,
                            isFirstRow = false,
                            isLastRow = false,
                            rightPanelFirstItemRequester = dummyFirstRequester,
                            activeCategoryRequester = activeCategoryRequester,
                        )
                    }
                }
            }

            SettingsChipSelectorRow(
                title = stringResource(R.string.settings_glass_day_night_title),
                options = GlassDayNightMode.entries,
                selectedOption = uiState.glassDayNightMode,
                keySelector = { it.storedValue },
                labelProvider = { mode ->
                    when (mode) {
                        GlassDayNightMode.AUTO -> stringResource(R.string.settings_glass_day_night_auto)
                        GlassDayNightMode.DAY -> stringResource(R.string.settings_glass_day_night_day)
                        GlassDayNightMode.NIGHT -> stringResource(R.string.settings_glass_day_night_night)
                    }
                },
                onSelect = onGlassDayNightModeChange,
                isFirstRow = false,
                isLastRow = false,
                rightPanelFirstItemRequester = dummyFirstRequester,
                activeCategoryRequester = activeCategoryRequester,
                segmented = true,
            )

            if (designProfile == PureGDesignProfile.NOTHING_DOT) {
                SettingsChipSelectorRow(
                    title = stringResource(R.string.settings_nothing_density_title),
                    options = NothingDotDensity.entries,
                    selectedOption = uiState.nothingDotDensity,
                    keySelector = { it.storedValue },
                    labelProvider = { stringResource(it.labelRes) },
                    onSelect = onNothingDotDensityChange,
                    isFirstRow = false,
                    isLastRow = false,
                    rightPanelFirstItemRequester = dummyFirstRequester,
                    activeCategoryRequester = activeCategoryRequester,
                )
                SettingsToggleCard(
                    title = stringResource(R.string.settings_nothing_dot_clock_title),
                    subtitle = stringResource(R.string.settings_nothing_dot_clock_desc),
                    checked = uiState.nothingDotMatrixClockEnabled,
                    onCheckedChange = onNothingDotMatrixClockEnabled,
                    iconRes = R.drawable.ic_screensaver,
                )
            }

            if (designProfile == PureGDesignProfile.NOTHING_MONO) {
                SettingsToggleCard(
                    title = stringResource(R.string.settings_nothing_mono_invert_title),
                    subtitle = stringResource(R.string.settings_nothing_mono_invert_desc),
                    checked = uiState.nothingMonoDirectInversion,
                    onCheckedChange = onNothingMonoDirectInversion,
                    iconRes = R.drawable.ic_contrast,
                )
            }
        }
    }

    // 2. Forma & Tamanho dos Ícones
    SettingsSectionGroup(title = stringResource(R.string.settings_acc_icons_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsChipSelectorRow(
                title = stringResource(R.string.settings_icon_shape_title),
                options = AppIconShape.entries,
                selectedOption = uiState.appIconShape,
                keySelector = { it.name },
                labelProvider = { stringResource(it.labelRes) },
                onSelect = onAppIconShapeChange,
                isFirstRow = false,
                isLastRow = false,
                rightPanelFirstItemRequester = dummyFirstRequester,
                activeCategoryRequester = activeCategoryRequester,
            )
            SettingsChipSelectorRow(
                title = stringResource(R.string.settings_icon_size_title),
                options = AppIconSize.entries,
                selectedOption = uiState.appIconSize,
                keySelector = { it.name },
                labelProvider = { stringResource(it.labelRes) },
                onSelect = onAppIconSizeChange,
                isFirstRow = false,
                isLastRow = false,
                rightPanelFirstItemRequester = dummyFirstRequester,
                activeCategoryRequester = activeCategoryRequester,
            )
            SettingsToggleCard(
                title = stringResource(R.string.settings_dominant_icon_accent_title),
                subtitle = stringResource(R.string.settings_dominant_icon_accent_desc),
                checked = uiState.dominantIconAccentEnabled,
                onCheckedChange = onDominantIconAccentEnabled,
                iconRes = R.drawable.ic_apps_grid,
            )
        }
    }

    // 3. Barra Superior & Ecrã Inicial
    SettingsSectionGroup(title = stringResource(R.string.settings_section_home_topbar_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsToggleCard(
                title = stringResource(R.string.settings_show_widgets_tab_title),
                subtitle = stringResource(R.string.settings_show_widgets_tab_desc),
                checked = uiState.showWidgetsTab,
                onCheckedChange = onShowWidgetsTab,
                iconRes = R.drawable.ic_widgets,
            )
            SettingsToggleCard(
                title = stringResource(R.string.settings_media_island_title),
                subtitle = stringResource(R.string.settings_media_island_desc),
                checked = uiState.mediaIslandEnabled,
                onCheckedChange = onMediaIslandEnabled,
                iconRes = R.drawable.ic_music_note,
            )
            if (BuildConfig.ENABLE_GITHUB_UPDATER) {
                SettingsToggleCard(
                    title = stringResource(R.string.settings_topbar_vpn_badge_title),
                    subtitle = stringResource(R.string.settings_topbar_vpn_badge_desc),
                    checked = uiState.topBarVpnBadgeEnabled,
                    onCheckedChange = onTopBarVpnBadgeEnabled,
                    iconRes = R.drawable.ic_dns,
                )
            }
        }
    }

    // 4. Mensagem Pessoal
    val pmSubtitle = when {
        !personalMessageState.isEnabled ->
            stringResource(R.string.settings_personal_message_desc_disabled)
        personalMessageState.feedUrl.isBlank() ->
            stringResource(R.string.settings_personal_message_desc_unset)
        else ->
            stringResource(
                R.string.settings_personal_message_desc_configured,
                personalMessageState.stats.promptsCount,
                personalMessageState.stats.totalMessagesCount,
            )
    }
    SettingsSectionGroup(title = stringResource(R.string.settings_personal_message_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsToggleCard(
                title = stringResource(R.string.settings_personal_message_title),
                subtitle = pmSubtitle,
                checked = personalMessageState.isEnabled,
                onCheckedChange = onPersonalMessageEnabledToggle,
                iconRes = R.drawable.ic_message_envelope,
                modifier = Modifier.settingsRightPanelItemFocus(
                    isFirstItem = false,
                    isLastItem = !personalMessageState.isEnabled,
                    rightPanelFirstItemRequester = dummyFirstRequester,
                    activeCategoryRequester = activeCategoryRequester,
                ),
            )
            if (personalMessageState.isEnabled) {
                val hasUrl = personalMessageState.feedUrl.isNotBlank()
                SettingsActionCard(
                    title = stringResource(R.string.settings_personal_message_url_title),
                    subtitle = if (hasUrl) {
                        stringResource(R.string.settings_personal_message_url_desc_set)
                    } else {
                        stringResource(R.string.settings_personal_message_url_desc_unset)
                    },
                    iconRes = R.drawable.ic_message_envelope,
                    accentColor = if (hasUrl) scheme.secondary else scheme.primary,
                    trailingBadge = if (hasUrl) stringResource(R.string.common_active) else null,
                    onClick = onOpenPersonalMessageUrlDialog,
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = false,
                        isLastItem = true,
                        rightPanelFirstItemRequester = dummyFirstRequester,
                        activeCategoryRequester = activeCategoryRequester,
                    ),
                )
            }
        }
    }
}
