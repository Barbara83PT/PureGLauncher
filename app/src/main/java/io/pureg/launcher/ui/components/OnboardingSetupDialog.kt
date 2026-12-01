package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens

/**
 * Assistente de configuração inicial (100% compatível com a Google Play Store):
 * 1) Idioma, 2) Estilo Visual (Google TV, Liquid Glass ou Nothing OS),
 * 3) Localidade/Meteorologia, 4) Botão Home via Acessibilidade oficial do Android TV.
 */
@Composable
fun OnboardingSetupDialog(
    selectedLanguageTag: String,
    selectedMenuThemeMode: MenuThemeMode,
    weatherState: WeatherState,
    dynamicWallpaper: DynamicWallpaperUiState,
    homeButtonConfig: HomeButtonConfig,
    onLanguageChange: (String) -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onDynamicWallpaperSearchCities: (String) -> Unit,
    onDynamicWallpaperSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onDynamicWallpaperSelectQuickCity: (String) -> Unit,
    onDynamicWallpaperClearCitySearch: () -> Unit,
    onDynamicWallpaperAutoDetectLocation: () -> Unit,
    onWeatherCityChange: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenHomeLauncherSettings: () -> Unit,
    onRefreshSystemModules: () -> Unit,
    onComplete: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showCityPicker by remember { mutableStateOf(false) }
    val primaryFocusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(step) {
        runCatching { primaryFocusRequester.requestFocus() }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshSystemModules()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val normalizedLang = LocaleHelper.normalizeSupportedLanguageTag(selectedLanguageTag)
    val automaticLabel = stringResource(R.string.device_mode_auto)
    val systemDefaultLabel = stringResource(R.string.settings_language_system)
    val languageSummary = remember(normalizedLang, automaticLabel, systemDefaultLabel) {
        LocaleHelper.formatSelectedLanguageSummary(
            languageTag = normalizedLang,
            automaticLabel = automaticLabel,
            systemDefaultLabel = systemDefaultLabel,
        )
    }

    val currentCity = dynamicWallpaper.cityName.ifBlank { weatherState.cityName }
    val homeActive = homeButtonConfig.isResolvedAsDefaultHome || homeButtonConfig.isEffectivelyActive

    Dialog(
        onDismissRequest = onComplete,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            val panelShape = MaterialTheme.shapes.large
            Surface(
                shape = panelShape,
                colors = SurfaceDefaults.colors(
                    containerColor = PureGTokens.SurfacePanel,
                    contentColor = PureGTokens.OnSurface,
                ),
                modifier = Modifier
                    .widthIn(min = 580.dp, max = 760.dp)
                    .border(BorderStroke(1.5.dp, PureGTokens.BorderStrong), panelShape),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_title),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                            ),
                            color = PureGTokens.OnSurface,
                        )
                        PureGStatusPill(
                            text = stringResource(R.string.onboarding_step_badge, step + 1, 4),
                            containerColor = PureGColors.PrimaryContainer,
                            contentColor = PureGColors.PrimaryFixed,
                        )
                    }

                    when (step) {
                        0 -> {
                            Text(
                                text = stringResource(R.string.onboarding_step1_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = PureGColors.Primary,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_step1_desc),
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                color = PureGColors.OnSurfaceMuted,
                            )
                            PureGStatusPill(
                                text = stringResource(R.string.onboarding_current_value, languageSummary),
                                containerColor = PureGTokens.SurfaceCard,
                                contentColor = PureGTokens.OnSurface,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PureGFilterChip(
                                    label = stringResource(R.string.onboarding_choose_language),
                                    selected = true,
                                    onClick = { showLanguagePicker = true },
                                    modifier = Modifier.focusRequester(primaryFocusRequester),
                                )
                            }
                        }

                        1 -> {
                            val activeThemeLabel = when (selectedMenuThemeMode) {
                                MenuThemeMode.GOOGLE_TV -> stringResource(R.string.settings_menu_theme_google_tv)
                                MenuThemeMode.LIQUID_GLASS -> stringResource(R.string.settings_menu_theme_liquid_glass)
                                MenuThemeMode.NOTHING_OS -> stringResource(R.string.settings_menu_theme_nothing_os)
                            }
                            Text(
                                text = stringResource(R.string.onboarding_step_theme_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = PureGColors.Primary,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_step_theme_desc),
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                color = PureGColors.OnSurfaceMuted,
                            )
                            PureGStatusPill(
                                text = stringResource(R.string.onboarding_current_value, activeThemeLabel),
                                containerColor = PureGTokens.SurfaceCard,
                                contentColor = PureGTokens.OnSurface,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MenuThemeMode.entries.forEachIndexed { index, mode ->
                                    val label = when (mode) {
                                        MenuThemeMode.GOOGLE_TV -> stringResource(R.string.settings_menu_theme_google_tv)
                                        MenuThemeMode.LIQUID_GLASS -> stringResource(R.string.settings_menu_theme_liquid_glass)
                                        MenuThemeMode.NOTHING_OS -> stringResource(R.string.settings_menu_theme_nothing_os)
                                    }
                                    PureGFilterChip(
                                        label = label,
                                        selected = selectedMenuThemeMode == mode,
                                        onClick = { onMenuThemeModeChange(mode) },
                                        modifier = if (index == 0) {
                                            Modifier.focusRequester(primaryFocusRequester)
                                        } else {
                                            Modifier
                                        },
                                    )
                                }
                            }
                        }

                        2 -> {
                            Text(
                                text = stringResource(R.string.onboarding_step2_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = PureGColors.Primary,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_step2_desc),
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                color = PureGColors.OnSurfaceMuted,
                            )
                            PureGStatusPill(
                                text = if (currentCity.isNotBlank()) {
                                    stringResource(R.string.onboarding_current_value, currentCity)
                                } else {
                                    stringResource(R.string.onboarding_city_not_set)
                                },
                                containerColor = if (currentCity.isNotBlank()) {
                                    PureGColors.Secondary.copy(alpha = 0.22f)
                                } else {
                                    PureGTokens.SurfaceCard
                                },
                                contentColor = PureGTokens.OnSurface,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PureGFilterChip(
                                    label = stringResource(R.string.onboarding_detect_location),
                                    selected = true,
                                    onClick = onDynamicWallpaperAutoDetectLocation,
                                    modifier = Modifier.focusRequester(primaryFocusRequester),
                                )
                                PureGFilterChip(
                                    label = stringResource(R.string.onboarding_choose_city),
                                    selected = false,
                                    onClick = { showCityPicker = true },
                                )
                            }
                        }

                        else -> {
                            Text(
                                text = stringResource(R.string.onboarding_step3_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = PureGColors.Primary,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_step3_desc),
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                color = PureGColors.OnSurfaceMuted,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_step3_disclosure),
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = PureGColors.OnSurfaceMuted.copy(alpha = 0.85f),
                            )
                            PureGStatusPill(
                                text = if (homeActive) {
                                    stringResource(R.string.home_button_status_active_title)
                                } else {
                                    stringResource(R.string.home_button_status_inactive_title)
                                },
                                containerColor = if (homeActive) {
                                    PureGColors.Secondary.copy(alpha = 0.25f)
                                } else {
                                    PureGTokens.SurfaceCard
                                },
                                contentColor = PureGTokens.OnSurface,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PureGFilterChip(
                                    label = stringResource(R.string.home_button_open_accessibility),
                                    selected = !homeActive,
                                    onClick = onOpenAccessibilitySettings,
                                    modifier = Modifier.focusRequester(primaryFocusRequester),
                                )
                                PureGFilterChip(
                                    label = stringResource(R.string.onboarding_open_home_picker),
                                    selected = false,
                                    onClick = onOpenHomeLauncherSettings,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (step > 0) {
                                PureGFilterChip(
                                    label = stringResource(R.string.onboarding_back),
                                    selected = false,
                                    onClick = { step -= 1 },
                                )
                            }
                            PureGFilterChip(
                                label = stringResource(R.string.onboarding_skip),
                                selected = false,
                                onClick = onComplete,
                            )
                        }

                        PureGFilterChip(
                            label = if (step < 3) {
                                stringResource(R.string.onboarding_next)
                            } else {
                                stringResource(R.string.onboarding_finish)
                            },
                            selected = true,
                            onClick = {
                                if (step < 3) {
                                    step += 1
                                } else {
                                    onComplete()
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showLanguagePicker) {
        LanguageSelectorDialog(
            selectedLanguageTag = selectedLanguageTag,
            onSelectLanguage = { tag ->
                onLanguageChange(tag)
                showLanguagePicker = false
            },
            onDismiss = { showLanguagePicker = false },
        )
    }

    if (showCityPicker) {
        WeatherCityDialog(
            currentCity = currentCity,
            searchResults = dynamicWallpaper.citySearchResults,
            isSearching = dynamicWallpaper.isSearchingCities,
            onSearch = onDynamicWallpaperSearchCities,
            onSelectCity = { city ->
                onDynamicWallpaperSelectCity(city)
                onDynamicWallpaperClearCitySearch()
                showCityPicker = false
            },
            onSelectQuickCity = { cityName ->
                onDynamicWallpaperSelectQuickCity(cityName)
                onDynamicWallpaperClearCitySearch()
                showCityPicker = false
            },
            onAutoDetect = {
                onDynamicWallpaperAutoDetectLocation()
                onDynamicWallpaperClearCitySearch()
                showCityPicker = false
            },
            onClearCity = { onWeatherCityChange("") },
            onDismiss = {
                onDynamicWallpaperClearCitySearch()
                showCityPicker = false
            },
        )
    }
}
