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
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.screens.SettingsAppIconShapePreviewRow
import io.pureg.launcher.ui.screens.SettingsAppIconSizePreviewRow
import io.pureg.launcher.ui.screens.SettingsChipSelectorRow
import io.pureg.launcher.ui.screens.SettingsSectionGroup
import io.pureg.launcher.ui.screens.SettingsThemeDirectSelectorRow
import io.pureg.launcher.ui.screens.SettingsToggleCard
import io.pureg.launcher.ui.screens.settingsRightPanelItemFocus
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.PureGDesignProfile

/**
 * Painel modular **Aparência & Ecrã Inicial** simplificado para os 3 temas finais
 * (**PureG Material**, **PureG Glass**, **PureG Nothing**), com preview imediato à esquerda.
 */
@Composable
internal fun AppearanceSettingsPane(
    uiState: LauncherUiState,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    onFirstItemPlaced: () -> Unit,
    themeModeFocusRequesters: Map<MenuThemeMode, FocusRequester> = emptyMap(),
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onNothingDotDensityChange: (NothingDotDensity) -> Unit,
    onNothingDotMatrixClockEnabled: (Boolean) -> Unit,
    onGlassDayNightModeChange: (GlassDayNightMode) -> Unit,
    onAppIconShapeChange: (AppIconShape) -> Unit,
    onAppIconSizeChange: (AppIconSize) -> Unit,
    onDominantIconAccentEnabled: (Boolean) -> Unit,
    onExpressiveFocusScaleEnabled: (Boolean) -> Unit,
    onShowHomeAppLabels: (Boolean) -> Unit,
    onMediaIslandEnabled: (Boolean) -> Unit,
    onTopBarVpnBadgeEnabled: (Boolean) -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val designProfile = scheme.profile
    val dummyFirstRequester = remember { FocusRequester() }

    // 1. Tema (3 cartões diretos: PureG Material, PureG Glass, PureG Nothing)
    SettingsSectionGroup(
        title = stringResource(R.string.settings_menu_theme_title),
        showTopDivider = false,
    ) {
        SettingsThemeDirectSelectorRow(
            selectedMode = uiState.menuThemeMode,
            onSelect = onMenuThemeModeChange,
            isFirstRow = true,
            isLastRow = false,
            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
            activeCategoryRequester = activeCategoryRequester,
            onFirstItemPlaced = onFirstItemPlaced,
            modeFocusRequesters = themeModeFocusRequesters,
        )
    }

    // 2. Iluminação & Cor (Automático / Dia / Noite + ajustes específicos de Nothing)
    SettingsSectionGroup(title = stringResource(R.string.settings_glass_day_night_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsChipSelectorRow(
                title = null,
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
        }
    }

    // 3. Ícones & Mosaicos de Aplicações (Forma, Tamanho, Rótulos, Realce dominante e Escala de foco)
    SettingsSectionGroup(title = stringResource(R.string.settings_acc_icons_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsAppIconShapePreviewRow(
                title = stringResource(R.string.settings_icon_shape_title),
                selectedShape = uiState.appIconShape,
                onSelect = onAppIconShapeChange,
                rightPanelFirstItemRequester = dummyFirstRequester,
                activeCategoryRequester = activeCategoryRequester,
            )
            SettingsAppIconSizePreviewRow(
                title = stringResource(R.string.settings_icon_size_title),
                selectedSize = uiState.appIconSize,
                previewShape = uiState.appIconShape,
                onSelect = onAppIconSizeChange,
                rightPanelFirstItemRequester = dummyFirstRequester,
                activeCategoryRequester = activeCategoryRequester,
            )
            SettingsToggleCard(
                title = stringResource(R.string.settings_show_home_app_labels_title),
                subtitle = stringResource(R.string.settings_show_home_app_labels_desc),
                checked = uiState.showHomeAppLabels,
                onCheckedChange = onShowHomeAppLabels,
                iconRes = R.drawable.ic_apps_grid,
            )
            if (designProfile == PureGDesignProfile.MATERIAL_TONAL) {
                SettingsToggleCard(
                    title = stringResource(R.string.settings_dominant_icon_accent_title),
                    subtitle = stringResource(R.string.settings_dominant_icon_accent_desc),
                    checked = uiState.dominantIconAccentEnabled,
                    onCheckedChange = onDominantIconAccentEnabled,
                    iconRes = R.drawable.ic_apps_grid,
                )
            }
            SettingsToggleCard(
                title = stringResource(R.string.settings_expressive_focus_scale_title),
                subtitle = stringResource(R.string.settings_expressive_focus_scale_desc),
                checked = uiState.expressiveFocusScaleEnabled,
                onCheckedChange = onExpressiveFocusScaleEnabled,
                iconRes = R.drawable.ic_remote,
            )
        }
    }

    // 4. Ecrã Inicial & Barra Superior (Ilha Dinâmica e Atalho de VPN apenas github)
    SettingsSectionGroup(title = stringResource(R.string.settings_section_home_topbar_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsToggleCard(
                title = stringResource(R.string.settings_media_island_title),
                subtitle = stringResource(R.string.settings_media_island_desc),
                checked = uiState.mediaIslandEnabled,
                onCheckedChange = onMediaIslandEnabled,
                iconRes = R.drawable.ic_music_note,
                modifier = Modifier.settingsRightPanelItemFocus(
                    isFirstItem = false,
                    isLastItem = !BuildConfig.ENABLE_GITHUB_UPDATER,
                    rightPanelFirstItemRequester = dummyFirstRequester,
                    activeCategoryRequester = activeCategoryRequester,
                ),
            )
            if (BuildConfig.ENABLE_GITHUB_UPDATER) {
                SettingsToggleCard(
                    title = stringResource(R.string.settings_topbar_vpn_badge_title),
                    subtitle = stringResource(R.string.settings_topbar_vpn_badge_desc),
                    checked = uiState.topBarVpnBadgeEnabled,
                    onCheckedChange = onTopBarVpnBadgeEnabled,
                    iconRes = R.drawable.ic_dns,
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
