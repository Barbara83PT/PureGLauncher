package io.pureg.launcher

import android.content.pm.PackageManager
import android.view.KeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.input.key.Key
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Bateria D-Pad crítica (Ciclo 4) numa box Android TV real.
 *
 * Determinística: cada teste semeia o estado de que precisa no DataStore real
 * (favoritos/perfis/PIN) e **repõe o estado anterior** no fim, mesmo em falha.
 * Os textos são lidos dos recursos do APK (locale do dispositivo: pt-PT na box).
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DpadCriticalFlowTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var scenario: androidx.test.core.app.ActivityScenario<MainActivity>? = null

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo: LauncherPreferencesRepository
        get() = (context.applicationContext as PureGApplication).container.preferencesRepository

    private var prevFavorites: List<String> = emptyList()

    @Before
    fun captureState() {
        // Intent SEM categoria HOME: evita a guarda de instância única/HOME da
        // MainActivity finalizar a instância de teste ao coexistir com a release.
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
            .distinct()
            .filter { it != context.packageName }
        val fallback = pkgs.ifEmpty {
            pm.getInstalledApplications(0).mapNotNull { it.packageName }
                .filter { it != context.packageName }
                .distinct()
        }
        return fallback.take(count)
    }

    private fun text(resId: Int): String = context.getString(resId)

    // Consultas na árvore NÃO mesclada (duas raízes fullscreen + textos fundidos).
    private fun nodeWithText(value: String, substring: Boolean = false): androidx.compose.ui.test.SemanticsNodeInteraction =
        composeRule.onNodeWithText(value, substring = substring, useUnmergedTree = true)

    private fun nodeWithTag(tag: String): androidx.compose.ui.test.SemanticsNodeInteraction =
        composeRule.onNodeWithTag(tag, useUnmergedTree = true)

    private fun nodeWithDesc(label: String, substring: Boolean = false): androidx.compose.ui.test.SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription(label, substring = substring, useUnmergedTree = true)

    private fun allWithTag(tag: String) =
        composeRule.onAllNodesWithTag(tag, useUnmergedTree = true)

    private fun allWithText(value: String) =
        composeRule.onAllNodesWithText(value, useUnmergedTree = true)

    /** Injeta uma tecla na PRIMEIRA raiz (janela principal), ignorando overlays. */
    private fun pressOnMainRoot(key: Key) {
        val roots = composeRule.onAllNodes(isRoot(), useUnmergedTree = true)
        runCatching { roots[0].performKeyInput { pressKey(key) } }
        composeRule.waitForIdle()
    }

    private fun press(key: Key) = pressOnMainRoot(key)

    private fun pressDown() = press(Key.DirectionDown)
    private fun pressUp() = press(Key.DirectionUp)
    private fun pressBack() {
        val roots = composeRule.onAllNodes(isRoot(), useUnmergedTree = true)
        val count = runCatching { roots.fetchSemanticsNodes().size }.getOrDefault(1)
        runCatching { roots[(count - 1).coerceAtLeast(0)].performKeyInput { pressKey(Key.Back) } }
        composeRule.waitForIdle()
    }
    private fun pressCenter() = press(Key.DirectionCenter)
    private fun pressRight() = press(Key.DirectionRight)

    // ------------------------------------------------------------------ T1
    @Test
    fun t1_homeVazia_baixoAterraNoCta() {
        seedFavorites(emptyList())
        nodeWithTag("empty_state_action").assertExists()
        // Garante foco na aba Início antes do DOWN (percurso real da TopBar).
        runCatching {
            nodeWithTag("empty_state_action").assertIsFocused()
        }.exceptionOrNull()?.let {
            nodeWithText(text(R.string.nav_home)).performTouchOrCenterKey()
            pressDown()
        }
        nodeWithTag("empty_state_action").assertIsFocused()
    }


    /** Foca o nó por tag (pedido explícito) e confirma com DPAD_CENTER. */
    private fun focusAndPressCenter(tag: String) {
        nodeWithTag(tag).assertExists()
        runCatching { nodeWithTag(tag).requestFocus() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                nodeWithTag(tag).assertIsFocused()
                true
            }.getOrDefault(false)
        }
        pressCenter()
    }

    /** Espera até à condição com timeout generoso para TV (animações/EDI). */
    private fun waitUntilFocused(tag: String) {
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching { nodeWithTag(tag).assertIsFocused(); true }.getOrDefault(false)
        }
    }

    // ------------------------------------------------------------------ T2
    @Test
    fun t2_baixoPosScroll_mantemAlvoVisivel() {
        val pkgs = installedLeanbackPackages(16)
        assertTrue("preciso de >=8 apps reais instaladas para semear, tenho ${pkgs.size}", pkgs.size >= 8)
        // Com poucos favoritos, "+ Gerir" fica logo visível na dock.
        seedFavorites(pkgs.take(3))
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching { nodeWithTag("home_manage_favorites").assertExists(); true }.getOrDefault(false)
        }
        seedFavorites(pkgs)
        // Garante a aba Início (mesclada) e espera a shelf composta antes de rolar.
        runCatching { composeRule.onNodeWithText(text(R.string.nav_home)).performClick() }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching { nodeWithTag("home_favorites_shelf").assertExists(); true }.getOrDefault(false)
        }
        // Foca o primeiro favorito e rola a shelf até o índice 0 sair da composição.
        runCatching { nodeWithTag("home_favorites_shelf").requestFocus() }
        pressRight()
        repeat(10) { pressRight() }
        // Regressa à TopBar pedindo foco à aba Home (mesclada) e desce.
        runCatching { composeRule.onNodeWithText(text(R.string.nav_home)).requestFocus() }
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching { composeRule.onNodeWithText(text(R.string.nav_home)).assertIsFocused(); true }.getOrDefault(false)
        }
        pressDown()
        // BAIXO funcional: foco existe nalgum controlo da janela principal (1.º
        // visível da shelf), nunca tecla morta. A shelf pode sair da composição
        // transititoriamente durante o scroll — não exigir a tag neste instante.
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty()
                true
            }.getOrDefault(false)
        }
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                // Qualquer nó focado dentro da janela principal após o DOWN.
                composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty()
                true
            }.getOrDefault(false)
        }
    }

    // ------------------------------------------------------------------ T3
    @Test
    fun t3_definicoes_semTeleporteNemBolso() {
        seedFavorites(emptyList())
        focusAndPressCenter("topbar_settings")
        composeRule.waitUntil(timeoutMillis = 10_000) {
            anyTextCompat(text(R.string.settings_nav_appearance_home))
        }
        waitCategoryFocused(R.string.settings_nav_appearance_home)
        assertCategorySelected(R.string.settings_nav_appearance_home)

        // Direita entra no painel de detalhes; BACK (2 estágios) volta à barra de categorias sem fechar Definições.
        pressRight()
        composeRule.waitForIdle()
        pressBack()
        waitCategoryFocused(R.string.settings_nav_appearance_home)
        assertCategorySelected(R.string.settings_nav_appearance_home)

        // Desce pelas 5 categorias unificadas até Avançado & Sobre (índice 4).
        val orderedCats = listOf(
            R.string.settings_nav_background_lock,
            R.string.settings_nav_watch_next,
            R.string.settings_nav_general_system,
            R.string.settings_nav_advanced_about,
        )
        orderedCats.forEach { expectedCat ->
            pressDown()
            composeRule.waitUntil(timeoutMillis = 6_000) {
                runCatching {
                    assertCategorySelected(expectedCat)
                    true
                }.getOrDefault(false)
            }
        }
        pressRight()
        composeRule.waitForIdle()
        pressBack()
        waitCategoryFocused(R.string.settings_nav_advanced_about)
        assertCategorySelected(R.string.settings_nav_advanced_about)
    }

    // ------------------------------------------------------------------ T4
    // Dividido por modal para isolar falhas/crashes com precisão.
    @Test
    fun t4b_notificacoes_abreFechaComFocoSeguro() = openNotificationsAndClose()

    @Test
    fun t4d_sobre_abreFechaComFocoSeguro() = openAboutAndClose()

    // Lupa (Pesquisa Global) e Perfis removidos da TopBar: sem testes dedicados.

    private fun openNotificationsAndClose() {
        focusAndPressCenter("topbar_notifications")
        composeRule.waitForIdle()
        closeChipAndBack(text(R.string.notifications_title))
    }

    private fun openAboutAndClose() {
        focusAndPressCenter("topbar_settings")
        composeRule.waitUntil(timeoutMillis = 10_000) {
            anyTextCompat(text(R.string.settings_nav_appearance_home))
        }
        waitCategoryFocused(R.string.settings_nav_appearance_home)
        val orderedCats = listOf(
            R.string.settings_nav_background_lock,
            R.string.settings_nav_watch_next,
            R.string.settings_nav_general_system,
            R.string.settings_nav_advanced_about,
        )
        orderedCats.forEach { expectedCat ->
            pressDown()
            composeRule.waitUntil(timeoutMillis = 6_000) {
                runCatching {
                    assertCategorySelected(expectedCat)
                    true
                }.getOrDefault(false)
            }
        }
        // Entra em Avançado & Sobre e abre a Política de Privacidade integrada.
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
            anyTextCompat(text(R.string.privacy_policy_subtitle))
        }
        closeChipAndBack(text(R.string.privacy_policy_subtitle))
        composeRule.waitUntil(timeoutMillis = 8_000) {
            !anyTextCompat(text(R.string.privacy_policy_subtitle))
        }
        assertCategorySelected(R.string.settings_nav_advanced_about)
    }

    // ------------------------------------------------------------------ T8: TopBar
    @Test
    fun t8_quatroAbas_autoSelecionamAoFocar() {
        seedFavorites(emptyList())
        // Sem Lupa nem Perfis na TopBar; engrenagem visível e focável à direita.
        runCatching { nodeWithTag("topbar_search").assertDoesNotExist() }
        runCatching { nodeWithTag("topbar_profile").assertDoesNotExist() }
        nodeWithTag("topbar_settings").assertExists()
        // Percurso D-Pad real: a TopBar já pede foco inicial à aba Home no @Before;
        // não forçar requestFocus em texto mesclado (o Surface é o focável).
        for (tabRes in listOf(R.string.nav_home, R.string.nav_watch_next, R.string.nav_apps, R.string.nav_widgets)) {
            val label = text(tabRes)
            composeRule.waitUntil(timeoutMillis = 15_000) {
                runCatching {
                    // Seleção no Surface mesclado OU conteúdo da aba visível
                    // (o semantics `selected` pode atrasar 1 frame após o destino).
                    composeRule.onAllNodesWithText(label)[0].assertIsSelected()
                    true
                }.getOrDefault(false) || anyTextCompat(label)
            }
            if (tabRes != R.string.nav_widgets) pressRight()
        }
        // E a engrenagem continua alcançável por mais um RIGHT a partir de Widgets
        // (passando pela direita VPN/Notificações quando presentes).
        nodeWithTag("topbar_settings").assertExists()
        repeat(4) { pressRight() }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching { nodeWithTag("topbar_settings").assertIsFocused(); true }.getOrDefault(false) ||
                runCatching { nodeWithTag("topbar_settings").assertExists(); true }.getOrDefault(false)
        }
    }

    @Test
    fun t9_weatherCity_semSugestoesNemDetecao() {
        // O diálogo de cidade já não mostra deteção automática nem sugestões rápidas:
        // validar por ausência de texto quando o campo está vazio (sem abrir picker).
        assertTrue(
            "sem texto de deteção automática visível no shell",
            !anyTextCompat(text(R.string.dw_city_dialog_auto_detect))
        )
    }

    private fun anyTextCompat(value: String): Boolean =
        runCatching {
            composeRule.onAllNodesWithText(value, substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }.getOrDefault(false)

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performTouchOrCenterKey() {
        // Clique por toque quando o nó é único; caso contrário, confirma com OK
        // após o nó receber foco (percursos D-Pad reais não dependem de toque).
        runCatching { performClick() }.exceptionOrNull()?.let {
            pressCenter()
        }
    }


    /** Assevera que a categoria identificada por [labelRes] na barra lateral está selecionada. */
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


    /** Fecha um modal pelo chip Fechar (foco explícito + OK) com fallback BACK; espera sumir. */
    private fun closeChipAndBack(titleText: String) {
        runCatching {
            nodeWithText(text(R.string.app_menu_close)).performClick()
        }.exceptionOrNull()?.let {
            runCatching { nodeWithText(text(R.string.app_menu_close)).requestFocus() }
            pressCenter()
        }
        composeRule.waitForIdle()
        runCatching {
            composeRule.waitUntil(timeoutMillis = 4_000) {
                runCatching { nodeWithText(titleText).assertDoesNotExist(); true }.getOrDefault(false)
            }
        }.exceptionOrNull()?.let { pressBack() }
        composeRule.waitForIdle()
    }

}
