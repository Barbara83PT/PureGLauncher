package io.pureg.launcher.ui.themes.nothing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.weather.MoonWeatherInfo
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.components.MoonPhaseIcon
import io.pureg.launcher.ui.components.SettingsSystemStatus
import io.pureg.launcher.ui.components.WeatherConditionIcon
import io.pureg.launcher.ui.components.readSettingsSystemStatus
import io.pureg.launcher.ui.theme.LocalNothingDotMatrixClockEnabled
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Herói modular do ecrã Início do tema **PureG Nothing** (Stitch `nothing_os_home_menu_contextual`):
 * relógio dot-matrix grande com linha de data em cima + 2 módulos técnicos bento
 * (`Meteorologia` e `Estado do Sistema`) com dados 100% reais do launcher —
 * meteorologia configurada, DNS privado ativo e leitura única (IO) de RAM/armazenamento.
 * Foco, navegação D-Pad e `LauncherViewModel` permanecem 100% partilhados.
 */
@Composable
internal fun NothingHomeHero(
    timeText: String,
    dateLine: String,
    weatherState: WeatherState,
    ink: androidx.compose.ui.graphics.Color,
    inkSecondary: androidx.compose.ui.graphics.Color,
    inkShadow: Shadow?,
    moduleContainer: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    moonInfo: MoonWeatherInfo? = null,
    onWeatherClick: (() -> Unit)? = null,
    weatherModifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val dotClockEnabled = LocalNothingDotMatrixClockEnabled.current
    val context = LocalContext.current

    var systemStatus by remember { mutableStateOf(SettingsSystemStatus()) }
    LaunchedEffect(Unit) {
        systemStatus = withContext(Dispatchers.IO) { readSettingsSystemStatus(context) }
    }

    val locale = Locale.getDefault()
    val freeStorageGb = (systemStatus.storageTotalGb - systemStatus.storageUsedGb).coerceAtLeast(0f)
    val storageRamLine = String.format(
        locale,
        "%.1f / %.1f GB · RAM %.1f GB",
        freeStorageGb,
        systemStatus.storageTotalGb,
        systemStatus.ramUsedGb,
    )

    Column(
        modifier = modifier
            .widthIn(max = 560.dp)
            .padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val useDayClockPlate = scheme.isDay
        val heroClockShadow = if (useDayClockPlate) null else inkShadow
        val heroClockInk = if (useDayClockPlate) scheme.onSurface else ink
        val heroClockInkSecondary = if (useDayClockPlate) scheme.onSurfaceVariant else inkSecondary
        val heroPlateShape = nothingPanelShape(scheme)
        Column(
            modifier = if (useDayClockPlate) {
                Modifier
                    .background(scheme.surfaceContainerLow.copy(alpha = 0.72f), heroPlateShape)
                    .border(1.dp, scheme.sheetBorder, heroPlateShape)
                    .then(
                        Modifier.nothingPanelDotGrid(
                            ultraLightActive = ultraLight,
                            dotColor = scheme.onSurface.copy(alpha = 0.08f),
                        ),
                    )
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            } else {
                Modifier
            },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DotIndicator(
                    color = rememberNothingDotTokens().focusDot,
                    sizeDp = 8.dp,
                )
                Text(
                    text = dateLine.uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        shadow = heroClockShadow,
                    ),
                    color = heroClockInkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = timeText,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = if (dotClockEnabled) scheme.displayFont else scheme.headlineFont,
                    fontFeatureSettings = "tnum",
                    fontWeight = if (dotClockEnabled) FontWeight.Normal else FontWeight.Bold,
                    fontSize = 64.sp,
                    lineHeight = 66.sp,
                    letterSpacing = 1.sp,
                    shadow = heroClockShadow,
                ),
                color = heroClockInk,
                maxLines = 1,
            )
        }

        val moduleInk = scheme.onSurface
        val moduleInkSecondary = scheme.onSurfaceVariant
        val nothingTokens = rememberNothingDotTokens()
        var weatherModuleFocused by remember { mutableStateOf(false) }
        val weatherInk = if (weatherModuleFocused && !scheme.isDay) scheme.itemFocusedText else moduleInk
        val weatherInkSecondary = if (weatherModuleFocused && !scheme.isDay) {
            scheme.itemFocusedText.copy(alpha = 0.82f)
        } else {
            moduleInkSecondary
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            NothingHeroModule(
                scheme = scheme,
                container = moduleContainer,
                ultraLight = ultraLight,
                onClick = onWeatherClick,
                modifier = weatherModifier
                    .weight(1f)
                    .onFocusChanged { weatherModuleFocused = it.isFocused },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = weatherState.cityName.ifBlank {
                            stringResource(R.string.widgets_weather_title_simple)
                        }.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = weatherInkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    WeatherConditionIcon(
                        condition = weatherState.condition,
                        isNight = weatherState.isNight,
                        tint = when {
                            weatherModuleFocused -> weatherInk
                            !weatherState.isConfigured -> scheme.primary
                            else -> weatherInkSecondary
                        },
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (!weatherState.isConfigured) {
                    Text(
                        text = stringResource(R.string.home_weather_set_city).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = weatherInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = weatherState.temperatureCelsius?.let { "$it°C" } ?: "--",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = scheme.displayFont,
                                fontFeatureSettings = "tnum",
                                fontSize = 26.sp,
                                lineHeight = 28.sp,
                            ),
                            color = weatherInk,
                        )
                        Text(
                            text = when {
                                weatherState.isLoading && weatherState.temperatureCelsius == null ->
                                    stringResource(R.string.weather_loading)

                                weatherState.temperatureCelsius == null -> stringResource(R.string.weather_error)
                                else -> stringResource(weatherState.conditionLabelRes())
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = scheme.bodyFont,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                            ),
                            color = weatherInkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (moonInfo != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MoonPhaseIcon(
                                phase = moonInfo.phase,
                                tint = weatherInkSecondary,
                                isObscuredByClouds = moonInfo.isObscuredByClouds,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "${stringResource(moonInfo.phase.labelRes)} · ${moonInfo.illuminationPercent}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = scheme.displayFont,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    letterSpacing = 0.6.sp,
                                ),
                                color = weatherInkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            NothingHeroModule(
                scheme = scheme,
                container = moduleContainer,
                ultraLight = ultraLight,
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nothing_system_module_title).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = moduleInkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    DotIndicator(
                        color = nothingTokens.focusDot,
                        sizeDp = 8.dp,
                    )
                }
                Text(
                    text = storageRamLine,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = scheme.labelFont,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.1.sp,
                    ),
                    color = moduleInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Módulo técnico bento `12.dp` com grelha dot-matrix `8.dp` (condicional a `!ultraLightActive`). */
@Composable
private fun NothingHeroModule(
    scheme: PureGVisualScheme,
    container: androidx.compose.ui.graphics.Color,
    ultraLight: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val panelShape = nothingPanelShape(scheme)
    val dotGridAlpha = if (scheme.isDay) 0.08f else 0.06f
    val dayFocusedBg = scheme.surfaceContainerHighest.copy(alpha = 0.94f)
    val innerContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    Modifier.nothingPanelDotGrid(
                        ultraLightActive = ultraLight,
                        dotColor = scheme.onSurface.copy(alpha = dotGridAlpha),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
    if (onClick != null) {
        androidx.tv.material3.Surface(
            onClick = onClick,
            modifier = modifier,
            shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = panelShape),
            colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                containerColor = container,
                contentColor = scheme.onSurface,
                focusedContainerColor = if (scheme.isDay) dayFocusedBg else scheme.itemFocusedBg,
                focusedContentColor = if (scheme.isDay) scheme.onSurface else scheme.itemFocusedText,
                pressedContainerColor = if (scheme.isDay) dayFocusedBg else scheme.itemFocusedBg,
                pressedContentColor = if (scheme.isDay) scheme.onSurface else scheme.itemFocusedText,
            ),
            border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                border = androidx.tv.material3.Border(
                    border = androidx.compose.foundation.BorderStroke(1.dp, scheme.sheetBorder),
                    shape = panelShape,
                ),
                focusedBorder = androidx.tv.material3.Border(
                    border = androidx.compose.foundation.BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                    shape = panelShape,
                ),
            ),
            scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(
                focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
            ),
        ) {
            innerContent()
        }
    } else {
        Column(
            modifier = modifier
                .background(container, panelShape)
                .border(1.dp, scheme.sheetBorder, panelShape)
                .then(
                    Modifier.nothingPanelDotGrid(
                        ultraLightActive = ultraLight,
                        dotColor = scheme.onSurface.copy(alpha = dotGridAlpha),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/**
 * Cabeçalho da Prateleira de Favoritas Nothing (Stitch): ponto cirúrgico + título dot-matrix
 * MAIÚSCULAS + contador técnico mono à esquerda; dica "Premir longo para menu" à direita.
 */
@Composable
internal fun NothingFavoritesHeader(
    favoriteCount: Int,
    ink: androidx.compose.ui.graphics.Color,
    inkSecondary: androidx.compose.ui.graphics.Color,
    inkShadow: Shadow?,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val locale = Locale.getDefault()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DotIndicator(
                color = rememberNothingDotTokens().focusDot,
                sizeDp = 8.dp,
            )
            Text(
                text = stringResource(R.string.home_favorites_title).uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.displayFont,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    shadow = inkShadow,
                ),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = String.format(locale, "%02d", favoriteCount),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                    fontFeatureSettings = "tnum",
                    shadow = inkShadow,
                ),
                color = inkSecondary,
                maxLines = 1,
            )
        }
        Text(
            text = stringResource(R.string.home_favorites_zen_hint).uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = scheme.labelFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
                shadow = inkShadow,
            ),
            color = inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
