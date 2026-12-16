package io.pureg.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.ui.WallpaperQaLabControls
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Painel privado de desenvolvimento e testes (Laboratório Dev).
 * Só é exposto quando [BuildConfig.ENABLE_DEV_LAB] é true (sempre false na edição playStore).
 */
@Composable
fun DevLabSettingsPane(
    uiState: LauncherUiState,
    firstItemFocusRequester: FocusRequester,
    backToLeftFocusRequester: FocusRequester,
    onOpenOnboardingNow: () -> Unit,
    onResetOnboardingFlag: () -> Unit,
    onTestScreensaverNow: () -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onDynamicWallpaperPreviewChange: (WallpaperPreviewOverride) -> Unit,
    onDynamicWallpaperResetPreview: () -> Unit,
    onDynamicWallpaperEnterFullScreen: () -> Unit,
    onShowWatchNextDiagnosticsToggle: (Boolean) -> Unit,
    onLiquidGlassToggle: (Boolean) -> Unit,
    onLiquidClockToggle: (Boolean) -> Unit,
    onPersonalMessageTestSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val perf = LocalPerformanceProfile.current
    val scheme = LocalPureGVisualScheme.current
    var fullscreenAssetName by remember { mutableStateOf<String?>(null) }

    val weatherAssets = remember(context) {
        runCatching {
            context.assets.list("wallpapers/packs/default")
                ?.filter { it.endsWith(".webp", ignoreCase = true) }
                ?.sorted()
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Banner privado
        item(key = "lab_banner") {
            val bannerShape = RoundedCornerShape(scheme.cardRadius)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(bannerShape)
                    .background(scheme.primaryContainer.copy(alpha = 0.72f))
                    .border(
                        BorderStroke(scheme.selectedBorderWidth, PureGTokens.BrandPink.copy(alpha = 0.55f)),
                        bannerShape,
                    )
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_dev_lab_banner_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(R.string.settings_dev_lab_banner_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
        }

        // Secção 1: Assistente Inicial e Ecrã de Bloqueio
        item(key = "lab_sec_flows") {
            SettingsSubsectionHeader(title = stringResource(R.string.settings_dev_lab_section_flows))
        }

        item(key = "lab_open_onboarding") {
            SettingsActionCard(
                title = stringResource(R.string.settings_dev_lab_open_onboarding_title),
                subtitle = stringResource(R.string.settings_dev_lab_open_onboarding_desc),
                iconRes = R.drawable.ic_tv,
                accentColor = scheme.primary,
                onClick = onOpenOnboardingNow,
                modifier = Modifier
                    .focusRequester(firstItemFocusRequester)
                    .focusProperties {
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = backToLeftFocusRequester,
                            end = FocusRequester.Cancel,
                        )
                    },
            )
        }

        item(key = "lab_reset_onboarding") {
            SettingsActionCard(
                title = stringResource(R.string.settings_dev_lab_reset_onboarding_title),
                subtitle = stringResource(R.string.settings_dev_lab_reset_onboarding_desc),
                iconRes = R.drawable.ic_restore,
                accentColor = scheme.tertiary,
                onClick = onResetOnboardingFlag,
                modifier = Modifier.focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            )
        }

        item(key = "lab_test_screensaver") {
            SettingsActionCard(
                title = stringResource(R.string.settings_dev_lab_test_screensaver_title),
                subtitle = stringResource(R.string.settings_dev_lab_test_screensaver_desc),
                iconRes = R.drawable.ic_screensaver,
                accentColor = scheme.primary,
                onClick = onTestScreensaverNow,
                modifier = Modifier.focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            )
        }

        item(key = "lab_cycle_theme") {
            val nextTheme = when (uiState.menuThemeMode) {
                MenuThemeMode.GOOGLE_TV -> MenuThemeMode.LIQUID_GLASS
                MenuThemeMode.LIQUID_GLASS -> MenuThemeMode.NOTHING_OS
                MenuThemeMode.NOTHING_OS -> MenuThemeMode.GOOGLE_TV
            }
            SettingsActionCard(
                title = stringResource(R.string.settings_dev_lab_cycle_theme_title),
                subtitle = when (uiState.menuThemeMode) {
                    MenuThemeMode.GOOGLE_TV -> stringResource(R.string.settings_menu_theme_google_tv)
                    MenuThemeMode.LIQUID_GLASS -> stringResource(R.string.settings_menu_theme_liquid_glass)
                    MenuThemeMode.NOTHING_OS -> stringResource(R.string.settings_menu_theme_nothing_os)
                },
                iconRes = R.drawable.ic_apps_grid,
                accentColor = scheme.secondary,
                onClick = { onMenuThemeModeChange(nextTheme) },
                modifier = Modifier.focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            )
        }

        // Secção 2: Galeria visual de todas as imagens do clima
        item(key = "lab_sec_gallery") {
            SettingsSubsectionHeader(
                title = stringResource(R.string.settings_dev_lab_gallery_title, weatherAssets.size),
            )
        }

        if (weatherAssets.isNotEmpty()) {
            item(key = "lab_weather_gallery_row") {
                val galleryShape = RoundedCornerShape(scheme.cardRadius)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    items(weatherAssets, key = { it }) { assetFile ->
                        val assetUri = "file:///android_asset/wallpapers/packs/default/$assetFile"
                        val thumbReq = remember(assetUri) {
                            ImageRequest.Builder(context)
                                .data(assetUri)
                                .size(256, 144)
                                .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
                                .allowRgb565(true)
                                .allowHardware(true)
                                .build()
                        }
                        Surface(
                            onClick = { fullscreenAssetName = assetFile },
                            shape = ClickableSurfaceDefaults.shape(shape = galleryShape),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = scheme.cardSurface,
                                focusedContainerColor = scheme.surfaceContainerHighest,
                                contentColor = scheme.onSurface,
                                focusedContentColor = scheme.onSurface,
                            ),
                            border = TvFocusDefaults.cardBorder(shape = galleryShape),
                            scale = TvFocusDefaults.cardScale(),
                            modifier = Modifier.width(196.dp),
                        ) {
                            Column {
                                AsyncImage(
                                    model = thumbReq,
                                    contentDescription = assetFile,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f),
                                )
                                Text(
                                    text = assetFile.removeSuffix(".webp").replace('_', ' '),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Secção 3: Simulador QA de Wallpaper (movido de Wallpaper Dinâmico)
        item(key = "lab_sec_qa") {
            SettingsSubsectionHeader(title = stringResource(R.string.dw_qa_section_title))
        }

        item(key = "lab_qa_controls") {
            WallpaperQaLabControls(
                uiState = uiState.dynamicWallpaperUiState,
                backToLeftFocusRequester = backToLeftFocusRequester,
                onUpdatePreviewOverride = onDynamicWallpaperPreviewChange,
                onResetPreviewOverride = onDynamicWallpaperResetPreview,
                onEnterFullScreenPreview = onDynamicWallpaperEnterFullScreen,
            )
        }

        // Secção 4: Ferramentas técnicas movidas dos submenus públicos
        item(key = "lab_sec_moved") {
            SettingsSubsectionHeader(title = stringResource(R.string.settings_dev_lab_section_moved))
        }

        item(key = "lab_watch_next_diag") {
            SettingsToggleCard(
                title = stringResource(R.string.settings_watch_next_diagnostics_title),
                subtitle = stringResource(R.string.settings_watch_next_diagnostics_desc),
                checked = uiState.showWatchNextDiagnostics,
                onCheckedChange = onShowWatchNextDiagnosticsToggle,
                iconRes = R.drawable.ic_shield_clean,
                modifier = Modifier.focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            )
        }

        item(key = "lab_liquid_glass") {
            SettingsToggleCard(
                title = stringResource(R.string.settings_liquid_glass_title),
                subtitle = stringResource(R.string.settings_liquid_glass_desc_agsl),
                checked = uiState.visualConfig.liquidGlassPreferenceEnabled && !uiState.visualConfig.ultraLightActive,
                onCheckedChange = onLiquidGlassToggle,
                iconRes = R.drawable.ic_wallpaper,
                modifier = Modifier.focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            )
        }

        item(key = "lab_liquid_clock") {
            SettingsToggleCard(
                title = stringResource(R.string.settings_liquid_clock_title),
                subtitle = stringResource(R.string.settings_liquid_clock_desc_active),
                checked = uiState.visualConfig.liquidClockPreferenceEnabled && !uiState.visualConfig.ultraLightActive,
                onCheckedChange = onLiquidClockToggle,
                iconRes = R.drawable.ic_screensaver,
                modifier = Modifier.focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            )
        }

        item(key = "lab_personal_msg_sync") {
            SettingsActionCard(
                title = stringResource(R.string.settings_personal_message_test_sync_title),
                subtitle = stringResource(R.string.settings_personal_message_test_sync_desc_idle),
                iconRes = R.drawable.ic_refresh,
                accentColor = scheme.primary,
                onClick = onPersonalMessageTestSync,
                modifier = Modifier.focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            )
        }

        // Secção 5: Diagnóstico rápido
        item(key = "lab_sec_diag") {
            SettingsSubsectionHeader(title = stringResource(R.string.settings_dev_lab_section_diag))
        }

        item(key = "lab_diag_card") {
            val diagShape = RoundedCornerShape(scheme.cardRadius)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(diagShape)
                    .background(scheme.cardSurface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val diagLines = listOf(
                    "Flavor: ${BuildConfig.EDITION_NAME} · DEV_LAB=${BuildConfig.ENABLE_DEV_LAB}",
                    "Versão: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})",
                    "Tema: ${uiState.menuThemeMode.storedValue} · Idioma: ${uiState.selectedLanguageTag.ifBlank { "auto" }}",
                    "RAM: ${perf.totalRamMb} MB (Low-RAM=${perf.isSystemLowRamDevice}) · Ultra-Leve=${uiState.visualConfig.ultraLightActive}",
                    "Acessibilidade Home: ${if (uiState.homeButtonConfig.isServiceEnabledInSystem) "Ativa" else "Inativa"}",
                )
                diagLines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }
            }
        }
    }

    fullscreenAssetName?.let { assetFile ->
        val focusReq = remember { FocusRequester() }
        val assetUri = "file:///android_asset/wallpapers/packs/default/$assetFile"
        LaunchedEffect(assetFile) { runCatching { focusReq.requestFocus() } }
        Dialog(
            onDismissRequest = { fullscreenAssetName = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .focusRequester(focusReq)
                    .focusable()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown) {
                            fullscreenAssetName = null
                            true
                        } else {
                            false
                        }
                    }
                    .clickable { fullscreenAssetName = null },
            ) {
                val fullscreenRequest = remember(assetUri) {
                    ImageRequest.Builder(context)
                        .data(assetUri)
                        .size(1280, 720)
                        .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
                        .allowRgb565(true)
                        .allowHardware(true)
                        .build()
                }
                AsyncImage(
                    model = fullscreenRequest,
                    contentDescription = assetFile,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 28.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(scheme.hudSurface)
                        .border(BorderStroke(1.dp, scheme.hudBorder), RoundedCornerShape(999.dp))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = assetFile.removeSuffix(".webp").replace('_', ' '),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                    )
                }
            }
        }
    }
}
