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
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Sinal Zero (ideia3): hairline vertical 2.dp #D71921 + relógio técnico direto sem caixa
        // + linha mono compacta (data · temperatura/condição completa · Lua %), sem truncagem.
        val nothingTokens = rememberNothingDotTokens()
        var weatherFocused by remember { mutableStateOf(false) }
        val signalInk = if (weatherFocused) scheme.itemFocusedText else ink
        val signalSub = if (weatherFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else inkSecondary
        val signalShadow = if (weatherFocused) null else inkShadow
        val signalShape = nothingChipShape(scheme)
        val weatherPart = when {
            !weatherState.isConfigured -> stringResource(R.string.home_weather_set_city).uppercase()
            weatherState.temperatureCelsius != null -> {
                val cond = stringResource(weatherState.conditionLabelRes()).uppercase()
                "${weatherState.temperatureCelsius}°C $cond"
            }
            weatherState.isLoading -> stringResource(R.string.weather_loading).uppercase()
            else -> "--°C"
        }
        val moonPart = if (moonInfo != null) {
            " · ${stringResource(moonInfo.phase.labelRes).uppercase()} ${moonInfo.illuminationPercent}%"
        } else {
            ""
        }
        val metaLine = "${dateLine.uppercase()} · $weatherPart$moonPart"

        androidx.tv.material3.Surface(
            onClick = onWeatherClick ?: {},
            modifier = weatherModifier.onFocusChanged { weatherFocused = it.isFocused },
            shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = signalShape),
            colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentColor = ink,
                focusedContainerColor = nothingTokens.focusSurface,
                focusedContentColor = nothingTokens.focusContent,
                pressedContainerColor = nothingTokens.focusSurface,
                pressedContentColor = nothingTokens.focusContent,
            ),
            border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                border = androidx.tv.material3.Border.None,
                focusedBorder = androidx.tv.material3.Border(
                    border = androidx.compose.foundation.BorderStroke(1.dp, nothingTokens.focusRing),
                    shape = signalShape,
                ),
            ),
            scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(
                focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
            ),
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Hairline vertical 2.dp #D71921
                Box(
                    modifier = Modifier
                        .size(width = 2.dp, height = 84.dp)
                        .background(nothingTokens.focusDot),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = if (dotClockEnabled) scheme.displayFont else scheme.headlineFont,
                            fontFeatureSettings = "tnum",
                            fontWeight = if (dotClockEnabled) FontWeight.Normal else FontWeight.Bold,
                            fontSize = 76.sp,
                            lineHeight = 76.sp,
                            letterSpacing = (-0.5).sp,
                            shadow = signalShadow,
                        ),
                        color = signalInk,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DotIndicator(
                            color = nothingTokens.focusDot,
                            sizeDp = 7.dp,
                        )
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = scheme.labelFont,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                                letterSpacing = 0.6.sp,
                                shadow = signalShadow,
                            ),
                            color = signalSub,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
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
    val dayFocusedBg = scheme.surfaceContainerHighest.copy(alpha = 0.94f)
    val innerContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
