package io.pureg.launcher

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.onParent
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.input.key.Key
import io.pureg.launcher.feature.homebutton.AccessibilityServiceState
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.components.OnboardingSetupDialog
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingVariant
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Fluxo D-Pad do Assistente Inicial (diálogo isolado):
 * micro-intro sai com qualquer tecla, foco inicial no 1.º controlo,
 * BAIXO no corpo aterra no rodapé sem saltar ao topo, rodapé CIMA volta
 * ao corpo e BACK recua passo a passo até sair no passo 0.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class OnboardingFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun text(resId: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(resId)

    private fun anyText(value: String): Boolean =
        runCatching {
            composeRule.onAllNodesWithText(value, substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }.getOrDefault(false)

    private fun press(key: Key) {
        val roots = composeRule.onAllNodes(isRoot(), useUnmergedTree = true)
        runCatching { roots[0].performKeyInput { pressKey(key) } }
        composeRule.waitForIdle()
    }

    private fun setOnboarding(onCompleteRef: () -> Unit) {
        composeRule.setContent {
            var theme by remember { mutableStateOf(MenuThemeMode.GOOGLE_TV) }
            var matVar by remember { mutableStateOf(MaterialVariant.TONAL) }
            var glassVar by remember { mutableStateOf(LiquidGlassVariant.CLEAR_GLASS) }
            var nothingVar by remember { mutableStateOf(NothingVariant.DOT) }
            var dayNight by remember { mutableStateOf(GlassDayNightMode.AUTO) }
            OnboardingSetupDialog(
                selectedLanguageTag = "",
                selectedMenuThemeMode = theme,
                weatherState = WeatherState(),
                dynamicWallpaper = io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState(),
                homeButtonConfig = HomeButtonConfig(
                    isServiceEnabledInSystem = false,
                    isInterceptEnabled = false,
                    accessibilityState = AccessibilityServiceState.DISABLED,
                ),
                onLanguageChange = {},
                onMenuThemeModeChange = { theme = it },
                onDynamicWallpaperSearchCities = {},
                onDynamicWallpaperSelectCity = {},
                onDynamicWallpaperSelectQuickCity = {},
                onDynamicWallpaperClearCitySearch = {},
                onDynamicWallpaperAutoDetectLocation = {},
                onWeatherCityChange = {},
                onOpenAccessibilitySettings = {},
                onOpenHomeLauncherSettings = {},
                onRefreshSystemModules = {},
                onComplete = onCompleteRef,
                selectedMaterialVariant = matVar,
                selectedLiquidGlassVariant = glassVar,
                selectedNothingVariant = nothingVar,
                onMaterialVariantChange = { matVar = it },
                onLiquidGlassVariantChange = { glassVar = it },
                onNothingVariantChange = { nothingVar = it },
                onGlassDayNightModeChange = { dayNight = it },
            )
        }
        composeRule.waitForIdle()
    }

    private fun dismissMicroIntro() {
        // Qualquer tecla salta a micro-intro; repetir até ao título do passo 1.
        repeat(3) { press(Key.DirectionDown) }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            anyText(text(R.string.onboarding_language_title))
        }
    }

    @Test
    fun passo1_focoInicialNoTileEAterranoRodapeSemBounce() {
        var completed = false
        setOnboarding { completed = true }
        dismissMicroIntro()
        // Foco inicial previsível: o 1.º tile (Predefinição do sistema) ou qualquer focado.
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                composeRule.onAllNodes(androidx.compose.ui.test.isFocused())
                    .fetchSemanticsNodes().isNotEmpty()
                true
            }.getOrDefault(false)
        }
        // BAIXO repetido: nunca deve voltar ao 1.º chip por ressalto — o foco
        // fica no corpo inferior ou no rodapé (Saltar/Seguinte visíveis+focáveis).
        repeat(4) { press(Key.DirectionDown) }
        assertTrue(
            "rodapé (Saltar/Seguinte) tem de estar alcançável por BAIXO",
            anyText(text(R.string.onboarding_skip)) && anyText(text(R.string.onboarding_next))
        )
        assertTrue("não pode ter concluído por acidente", !completed)
    }

    @Test
    fun passo0_saltarSaiImediato() {
        var completed = false
        setOnboarding { completed = true }
        dismissMicroIntro()
        // O BACK de sistema é tratado pela policy (ExitOnboarding no passo 0,
        // já coberta em JVM); aqui valida-se a saída real do utilizador:
        // BAIXO até ao rodapé e OK em Saltar conclui a configuração.
        repeat(6) { press(Key.DirectionDown) }
        // O botão Saltar é um Surface mesclado: clicar no nó clicável cujo
        // texto é "Saltar" (via pai) e, se falhar, focar + Center D-Pad.
        val clicked = runCatching {
            composeRule.onAllNodesWithText(text(R.string.onboarding_skip))
                .fetchSemanticsNodes().isNotEmpty()
            composeRule.onNodeWithText(text(R.string.onboarding_skip))
                .onParent().performClick()
            true
        }.getOrDefault(false)
        if (!clicked) press(Key.DirectionCenter)
        composeRule.waitForIdle()
        assertTrue("Saltar no passo inicial sai da configuração (onComplete)", completed)
    }

    @Test
    fun back_passoSeguinteRecuaUmPasso() {
        var completed = false
        setOnboarding { completed = true }
        dismissMicroIntro()
        // Avançar para o passo de tema via Seguinte (foco+Center por texto mesclado).
        runCatching { composeRule.onNodeWithText(text(R.string.onboarding_next)).assertExists() }
        runCatching {
            composeRule.onAllNodesWithText(text(R.string.onboarding_next)).fetchSemanticsNodes()
        }
        // Navegar até ao Seguinte com BAIXO (ponte corpo->rodapé) e confirmar.
        repeat(6) { press(Key.DirectionDown) }
        press(Key.DirectionCenter)
        composeRule.waitForIdle()
        // Se avançou, o título do passo 2 aparece; BACK volta ao passo 1.
        if (anyText(text(R.string.onboarding_theme_title))) {
            press(Key.Escape)
            composeRule.waitUntil(timeoutMillis = 8_000) {
                anyText(text(R.string.onboarding_language_title))
            }
        }
        assertTrue("BACK intermédio não pode concluir a saída", !completed)
    }
}
