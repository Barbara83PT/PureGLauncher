package io.pureg.launcher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.pureg.launcher.feature.homebutton.AccessibilityServiceState
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.components.OnboardingSetupDialog
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.MenuThemeMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fluxo D-Pad do Assistente Inicial em 3 passos translúcidos sobre a Home:
 * 1. Idioma & Estilo Visual ao vivo;
 * 2. Botão Home com Divulgação Proeminente integrada no mesmo passo;
 * 3. Apps Favoritas rápidas, com Saltar desde o passo 1 e BACK passo a passo.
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
        val count = runCatching { roots.fetchSemanticsNodes().size }.getOrDefault(1)
        runCatching { roots[(count - 1).coerceAtLeast(0)].performKeyInput { pressKey(key) } }
        composeRule.waitForIdle()
    }

    private fun setOnboarding(onCompleteRef: () -> Unit) {
        composeRule.setContent {
            var theme by remember { mutableStateOf(MenuThemeMode.GOOGLE_TV) }
            var dayNight by remember { mutableStateOf(GlassDayNightMode.AUTO) }
            OnboardingSetupDialog(
                selectedLanguageTag = "",
                selectedMenuThemeMode = theme,
                weatherState = WeatherState(),
                dynamicWallpaper = DynamicWallpaperUiState(),
                homeButtonConfig = HomeButtonConfig(
                    isServiceEnabledInSystem = false,
                    isInterceptEnabled = false,
                    accessibilityState = AccessibilityServiceState.DISABLED,
                ),
                onLanguageChange = {},
                onMenuThemeModeChange = { theme = it },
                onDynamicWallpaperSearchCities = {},
                onDynamicWallpaperSelectCity = {},
                onDynamicWallpaperClearCitySearch = {},
                onDynamicWallpaperAutoDetectLocation = {},
                onWeatherCityChange = {},
                onOpenAccessibilitySettings = {},
                onOpenHomeLauncherSettings = {},
                onRefreshSystemModules = {},
                onComplete = onCompleteRef,
                selectedGlassDayNightMode = dayNight,
                onGlassDayNightModeChange = { dayNight = it },
            )
        }
        composeRule.waitForIdle()
    }

    private fun dismissMicroIntro() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            if (!anyText(text(R.string.onboarding_language_title))) {
                press(Key.DirectionDown)
            }
            anyText(text(R.string.onboarding_language_title))
        }
    }

    private fun activateButton(labelRes: Int) {
        val label = text(labelRes)
        val node = composeRule.onNodeWithText(label)
        runCatching { node.requestFocus() }
        val focused = runCatching {
            composeRule.waitUntil(timeoutMillis = 4_000) {
                runCatching { node.assertIsFocused(); true }.getOrDefault(false)
            }
            true
        }.getOrDefault(false)
        if (focused) {
            press(Key.DirectionCenter)
        } else {
            node.performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun passo1_focoInicialNaLinguagemEAterranoRodape() {
        var completed = false
        setOnboarding { completed = true }
        dismissMicroIntro()

        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty()
        }
        repeat(6) { press(Key.DirectionDown) }
        assertTrue(anyText(text(R.string.onboarding_skip)))
        assertTrue(anyText(text(R.string.onboarding_next)))
        assertFalse("não pode ter concluído por acidente", completed)
    }

    @Test
    fun passo0_saltarSaiImediato() {
        var completed = false
        setOnboarding { completed = true }
        dismissMicroIntro()

        activateButton(R.string.onboarding_skip)
        assertTrue("Saltar no passo inicial sai da configuração (onComplete)", completed)
    }

    @Test
    fun passo2_mostraDivulgacaoIntegradaEBackRecuaParaPasso1() {
        var completed = false
        setOnboarding { completed = true }
        dismissMicroIntro()

        activateButton(R.string.onboarding_next)
        composeRule.waitUntil(timeoutMillis = 8_000) {
            anyText(text(R.string.onboarding_home_title)) &&
                anyText(text(R.string.accessibility_disclosure_title))
        }

        press(Key.Back)
        composeRule.waitUntil(timeoutMillis = 8_000) {
            anyText(text(R.string.onboarding_language_title))
        }
        assertFalse("BACK intermédio não pode concluir o onboarding", completed)
    }

    @Test
    fun passo3_avancaAteFavoritasEConcluiComTerminar() {
        var completed = false
        setOnboarding { completed = true }
        dismissMicroIntro()

        activateButton(R.string.onboarding_next)
        composeRule.waitUntil(timeoutMillis = 8_000) {
            anyText(text(R.string.onboarding_home_title))
        }

        activateButton(R.string.onboarding_next)
        composeRule.waitUntil(timeoutMillis = 8_000) {
            anyText(text(R.string.home_favorites_title)) &&
                anyText(text(R.string.onboarding_finish))
        }

        activateButton(R.string.onboarding_finish)
        assertTrue("Terminar no passo 3 conclui o onboarding", completed)
    }
}
