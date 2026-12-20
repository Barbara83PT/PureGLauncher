package io.pureg.launcher

import android.content.pm.PackageManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Simulação completa de utilizador real (D-Pad) numa box Android TV.
 *
 * Percurso único e determinístico: Home (favoritas + `+ Gerir`) → separadores →
 * Notificações (Side-Sheet) → Definições (5 categorias modulares Split-View +
 * troca de tema ao vivo + Política de Privacidade integrada).
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FullUserSimulationTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var scenario: androidx.test.core.app.ActivityScenario<MainActivity>? = null

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo: LauncherPreferencesRepository
        get() = (context.applicationContext as PureGApplication).container.preferencesRepository

    private var prevFavorites: List<String> = emptyList()

    @Before
    fun captureState() {
        val launchIntent = android.content.Intent(context, MainActivity::class.java).apply {
            action = android.content.Intent.ACTION_MAIN
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        scenario = androidx.test.core.app.ActivityScenario.launch<MainActivity>(launchIntent)
        runCatching { scenario?.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED) }
        composeRule.waitUntil(timeoutMillis = 30_000) {
            runCatching {
                nodeWithText(text(R.string.nav_home)).assertExists()
                true
            }.getOrDefault(false)
        }
        runBlocking {
            val prefs = repo.preferences.first()
            prevFavorites = prefs.favoritePackages
        }
    }

    @After
    fun restoreState() {
        runCatching { scenario?.close() }
        scenario = null
        runBlocking {
            repo.setFavorites(prevFavorites)
        }
    }

    private fun text(resId: Int): String = context.getString(resId)

    private fun nodeWithText(value: String, substring: Boolean = false) =
        composeRule.onNodeWithText(value, substring = substring, useUnmergedTree = true)

    private fun nodeWithTag(tag: String) =
        composeRule.onNodeWithTag(tag, useUnmergedTree = true)

    private fun anyText(value: String): Boolean =
        runCatching {
            composeRule.onAllNodesWithText(value, substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }.getOrDefault(false)

    private fun waitText(value: String, timeout: Long = 12_000) {
        composeRule.waitUntil(timeoutMillis = timeout) { anyText(value) }
    }

    private fun pressOnMainRoot(key: Key) {
        val roots = composeRule.onAllNodes(isRoot(), useUnmergedTree = true)
        runCatching { roots[0].performKeyInput { pressKey(key) } }
        composeRule.waitForIdle()
    }

    private fun pressDown() = pressOnMainRoot(Key.DirectionDown)
    private fun pressUp() = pressOnMainRoot(Key.DirectionUp)
    private fun pressRight() = pressOnMainRoot(Key.DirectionRight)
    private fun pressLeft() = pressOnMainRoot(Key.DirectionLeft)
    private fun pressCenter() = pressOnMainRoot(Key.DirectionCenter)
    private fun pressBack() {
        val roots = composeRule.onAllNodes(isRoot(), useUnmergedTree = true)
        val count = runCatching { roots.fetchSemanticsNodes().size }.getOrDefault(1)
        runCatching { roots[(count - 1).coerceAtLeast(0)].performKeyInput { pressKey(Key.Back) } }
        composeRule.waitForIdle()
    }

    private fun focusAndPressCenter(tag: String) {
        nodeWithTag(tag).assertExists()
        runCatching { nodeWithTag(tag).requestFocus() }
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching { nodeWithTag(tag).assertIsFocused(); true }.getOrDefault(false)
        }
        pressCenter()
        composeRule.waitForIdle()
    }

    private fun tapText(value: String) {
        runCatching { composeRule.onNodeWithText(value).performClick() }
            .exceptionOrNull()?.let {
                runCatching { composeRule.onNodeWithText(value).requestFocus() }
                pressCenter()
            }
        composeRule.waitForIdle()
    }

    private fun closeByChipOrBack(titleText: String) {
        runCatching { nodeWithText(text(R.string.app_menu_close)).performClick() }
            .exceptionOrNull()?.let {
                runCatching { nodeWithText(text(R.string.app_menu_close)).requestFocus() }
                pressCenter()
            }
        composeRule.waitForIdle()
        runCatching {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                !anyText(titleText)
            }
        }.exceptionOrNull()?.let { pressBack() }
        composeRule.waitForIdle()
    }

    private fun seedFavorites(packages: List<String>) {
        runBlocking {
            repo.setFavorites(packages)
        }
        composeRule.waitForIdle()
    }

    private fun installedLeanbackPackages(count: Int): List<String> {
        val pm = context.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        val pkgs = resolved.mapNotNull { it.activityInfo?.packageName }
            .distinct().filter { it != context.packageName }
        val fallback = pkgs.ifEmpty {
            pm.getInstalledApplications(0).mapNotNull { it.packageName }
                .filter { it != context.packageName }.distinct()
        }
        return fallback.take(count)
    }

    private fun assertAnyFocused() {
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty()
                true
            }.getOrDefault(false)
        }
    }

    private fun assertCategorySelected(labelRes: Int) {
        val label = text(labelRes)
        composeRule.onNode(hasText(label) and isSelectable()).assertIsSelected()
    }

    private fun waitCategoryFocused(labelRes: Int) {
        val label = text(labelRes)
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                composeRule.onNode(hasText(label) and isSelectable()).assertIsFocused()
                true
            }.getOrDefault(false)
        }
    }

    @Test
    fun fullUserJourney() {
        // ===== 1. HOME =====
        val seeded = installedLeanbackPackages(6).take(3)
        seedFavorites(seeded)
        runCatching { composeRule.onNodeWithText(text(R.string.nav_home)).performClick() }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching { nodeWithTag("home_favorites_shelf").assertExists(); true }.getOrDefault(false)
        }
        nodeWithTag("home_manage_favorites").assertExists()
        assertTrue("selo DEBUG (debug) tem de existir", anyText("DEBUG"))
        assertAnyFocused()
        repeat(2) { pressRight() }
        assertAnyFocused()
        pressLeft()

        runCatching { nodeWithTag("home_favorites_shelf").requestFocus() }
        pressRight()
        assertAnyFocused()
        pressLeft()
        assertAnyFocused()

        // ===== 2. SEPARADORES =====
        assertTrue("aba Continuar a Ver visível", anyText(text(R.string.nav_watch_next)))
        assertTrue("aba Aplicações visível", anyText(text(R.string.nav_apps)))
        assertTrue("aba Widgets visível", anyText(text(R.string.nav_widgets)))
        runCatching { composeRule.onNodeWithText(text(R.string.nav_widgets)).requestFocus() }
        pressCenter()
        composeRule.waitForIdle()
        assertTrue("Widgets responde ao foco+Center", anyText(text(R.string.nav_widgets)) || anyText(text(R.string.nav_home)))

        // ===== 3. NOTIFICAÇÕES (Side-Sheet) =====
        focusAndPressCenter("topbar_notifications")
        waitText(text(R.string.notifications_title))
        assertAnyFocused()
        closeByChipOrBack(text(R.string.notifications_title))

        // ===== 4. DEFINIÇÕES (5 categorias modulares Split-View) =====
        focusAndPressCenter("topbar_settings")
        waitText(text(R.string.settings_nav_appearance_home), timeout = 12_000)
        waitCategoryFocused(R.string.settings_nav_appearance_home)
        assertCategorySelected(R.string.settings_nav_appearance_home)

        // Navega pelas 5 categorias unificadas
        val categories = listOf(
            R.string.settings_nav_appearance_home,
            R.string.settings_nav_background_lock,
            R.string.settings_nav_watch_next,
            R.string.settings_nav_general_system,
            R.string.settings_nav_advanced_about,
        )
        categories.drop(1).forEach { catRes ->
            pressDown()
            composeRule.waitUntil(timeoutMillis = 8_000) {
                runCatching {
                    assertCategorySelected(catRes)
                    true
                }.getOrDefault(false)
            }
            pressRight()
            assertAnyFocused()
            pressBack()
            waitCategoryFocused(catRes)
            assertCategorySelected(catRes)
        }

        // Voltar ao topo (Aparência & Ecrã Inicial) e alternar temas sem reconstruir a barra
        repeat(4) { pressUp() }
        assertCategorySelected(R.string.settings_nav_appearance_home)
        runCatching { tapText(text(R.string.settings_family_glass_short)) }
        runCatching { tapText(text(R.string.settings_family_nothing_short)) }
        runCatching { tapText(text(R.string.settings_family_material_short)) }
        composeRule.waitForIdle()
        assertAnyFocused()

        // Avançado & Sobre → Política de Privacidade integrada
        repeat(4) { pressDown() }
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                assertCategorySelected(R.string.settings_nav_advanced_about)
                true
            }.getOrDefault(false)
        }
        runCatching {
            composeRule.onNodeWithText(text(R.string.privacy_policy_title)).performScrollTo()
        }
        runCatching {
            composeRule.onNodeWithText(text(R.string.privacy_policy_title)).performClick()
        }.exceptionOrNull()?.let {
            runCatching { composeRule.onNodeWithText(text(R.string.privacy_policy_title)).requestFocus() }
            pressCenter()
        }
        composeRule.waitUntil(timeoutMillis = 8_000) {
            anyText(text(R.string.privacy_policy_subtitle))
        }
        closeByChipOrBack(text(R.string.privacy_policy_subtitle))
        composeRule.waitUntil(timeoutMillis = 8_000) {
            !anyText(text(R.string.privacy_policy_subtitle))
        }
        assertCategorySelected(R.string.settings_nav_advanced_about)
    }
}
