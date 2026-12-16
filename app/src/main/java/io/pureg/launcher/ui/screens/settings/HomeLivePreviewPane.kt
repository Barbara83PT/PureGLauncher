package io.pureg.launcher.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.DebugBadge
import io.pureg.launcher.ui.components.SettingsPanelHeader
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.theme.LocalClockTickMillisFlow
import io.pureg.launcher.ui.theme.LocalNothingDotMatrixClockEnabled
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGPillShape
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Painel esquerdo não-focável do Split-View de Definições:
 * - Em **Aparência & Ecrã Inicial** e **Fundo & Protetor de Ecrã**, deixa o wallpaper real
 *   completamente visível por trás e apresenta uma pré-visualização ao vivo da Home
 *   (relógio, meteorologia, cartão de estilo e dock com o formato/tamanho/tema reais).
 * - Nas restantes categorias, mostra o resumo compacto do sistema e edição.
 */
@Composable
internal fun HomeLivePreviewPane(
    uiState: LauncherUiState,
    selectedCategory: SettingsSection,
    activeThemeLabel: String,
    editionLabel: String,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val clockTickMillis = LocalClockTickMillisFlow.current.collectAsStateWithLifecycle().value
    val weatherLabel = remember(uiState.weatherState.cityName, uiState.weatherState.temperatureCelsius) {
        val temp = uiState.weatherState.temperatureCelsius
        val city = uiState.weatherState.cityName
        when {
            temp != null && city.isNotBlank() -> "$city · ${temp}°"
            temp != null -> "${temp}°"
            city.isNotBlank() -> city
            else -> null
        }
    }

    val isLiveHomeShowcase = selectedCategory == SettingsSection.APPEARANCE ||
        selectedCategory == SettingsSection.BACKGROUND_LOCK

    if (isLiveHomeShowcase) {
        val locale = Locale.getDefault()
        val zonedNow = remember(clockTickMillis) {
            Instant.ofEpochMilli(clockTickMillis).atZone(ZoneId.systemDefault())
        }
        val timeText = remember(zonedNow, locale) {
            zonedNow.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
        }
        val dateText = remember(zonedNow, locale) {
            zonedNow.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        }
        val perf = LocalPerformanceProfile.current
        val dotMatrixClock = LocalNothingDotMatrixClockEnabled.current
        val dockShape = RoundedCornerShape(scheme.cardRadius)
        val badgeShape = if (scheme.profile.isGlass) PureGPillShape else RoundedCornerShape(scheme.chipRadius)
        val clockFont = if (scheme.profile == PureGDesignProfile.NOTHING_DOT && dotMatrixClock) {
            scheme.displayFont
        } else {
            scheme.headlineFont
        }

        Column(
            modifier = modifier
                .fillMaxHeight()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Topo: relógio + meteorologia reais sobre o wallpaper vivo (sem caixa opaca)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = clockFont,
                        fontWeight = if (scheme.profile == PureGDesignProfile.NOTHING_DOT) FontWeight.Bold else FontWeight.Light,
                        fontSize = 44.sp,
                        lineHeight = 46.sp,
                        letterSpacing = if (scheme.profile == PureGDesignProfile.NOTHING_DOT) 1.5.sp else (-1.2).sp,
                        fontFeatureSettings = "tnum",
                        shadow = scheme.wallpaperTextShadow,
                    ),
                    color = scheme.wallpaperText,
                    maxLines = 1,
                )
                Text(
                    text = listOfNotNull(dateText, weatherLabel).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                        shadow = scheme.wallpaperTextShadow,
                    ),
                    color = scheme.wallpaperText.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .background(
                            scheme.topBarFloatingBackground,
                            badgeShape,
                        )
                        .then(
                            if (scheme.profile.isMaterial) {
                                Modifier
                            } else {
                                Modifier.border(1.dp, scheme.sheetBorder, badgeShape)
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = activeThemeLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 12.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Fundo: mini-dock ao vivo das favoritas refletindo tema, forma e tamanho dos ícones
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (uiState.favoriteApps.isNotEmpty()) {
                    val iconDp = 42.dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(scheme.sheetSurface, dockShape)
                            .then(
                                if (scheme.profile.isMaterial) {
                                    Modifier
                                } else {
                                    Modifier.border(BorderStroke(1.dp, scheme.sheetBorder), dockShape)
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        uiState.favoriteApps.take(4).forEach { app ->
                            Box(
                                modifier = Modifier
                                    .size(iconDp)
                                    .clip(uiState.appIconShape.composeShape())
                                    .background(scheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                AsyncImage(
                                    model = AppIconRequest(
                                        packageName = app.packageName,
                                        activityName = app.activityName,
                                        preferBanner = uiState.appIconShape == AppIconShape.BANNER,
                                        targetWidthPx = 96,
                                        targetHeightPx = 96,
                                        preferRgb565 = perf.preferRgb565,
                                    ),
                                    contentDescription = app.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(4.dp),
                                )
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DebugBadge(showVersion = true)
                    Text(
                        text = stringResource(
                            R.string.app_version_badge_format,
                            editionLabel,
                            BuildConfig.VERSION_NAME,
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 12.sp,
                            shadow = scheme.wallpaperTextShadow,
                        ),
                        color = scheme.wallpaperText.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxHeight()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            val headerShape = RoundedCornerShape(scheme.cardRadius)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.sheetSurface, headerShape)
                    .then(
                        if (scheme.profile.isMaterial) {
                            Modifier
                        } else {
                            Modifier.border(1.dp, scheme.sheetBorder, headerShape)
                        },
                    )
                    .padding(14.dp),
            ) {
                SettingsPanelHeader(
                    weatherLabel = weatherLabel,
                    clockTickMillis = clockTickMillis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DebugBadge(showVersion = true)
                Text(
                    text = stringResource(
                        R.string.app_version_badge_format,
                        editionLabel,
                        BuildConfig.VERSION_NAME,
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = scheme.labelFont,
                        fontSize = 12.sp,
                        shadow = scheme.wallpaperTextShadow,
                    ),
                    color = scheme.wallpaperText.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
