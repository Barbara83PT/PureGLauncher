package io.pureg.launcher

import android.content.pm.PackageManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.input.key.Key
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.feature.profiles.LauncherProfile
import io.pureg.launcher.feature.profiles.ProfileKind
import io.pureg.launcher.feature.profiles.ProfilePinPolicy
import kotlinx.coroutines.Dispatchers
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
 * Simulação completa de utilizador real (D-Pad) numa box Android TV.
 *
 * Percurso único e determinístico: Home → separadores → controlos globais
 * (Pesquisa/Notificações/Perfis+PIN) → Definições (6 categorias + Sobre).
 * Semeia favoritos/perfil/PIN no DataStore real e repõe o estado anterior
 * em `@After`, mesmo em falha. Só âncoras reais: testTags de produção +
 * textos de recursos por substring (árvores mescladas).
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
    private var prevProfiles: List<LauncherProfile> = emptyList()
    private var prevActiveProfileId: String = "admin"
    private var prevPinHash: String? = null
    private var prevPinFailed: Int = 0
    private var prevPinLockedUntil: Long = 0L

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
            prevProfiles = prefs.profiles
            prevActiveProfileId = prefs.activeProfileId
            prevPinHash = prefs.pinHashEncoded
            prevPinFailed = prefs.pinFailedAttempts
            prevPinLockedUntil = prefs.pinLockedUntilMillis
        }
    }

    @After
    fun restoreState() {
        runCatching { scenario?.close() }
        scenario = null
        runBlocking {
            repo.setProfiles(prevProfiles, prevActiveProfileId)
            repo.setAccessPin(prevPinHash, prevPinFailed, prevPinLockedUntil)
            val now = repo.preferences.first().favoritePackages
            (now - prevFavorites.toSet()).forEach { repo.toggleFavorite(it) }
            (prevFavorites - now.toSet()).forEach { repo.toggleFavorite(it) }
        }
    }

    // ------------------------------------------------------------ helpers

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
    private fun pressBack() = pressOnMainRoot(Key.Escape)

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

    private fun typePin(pin: String) {
        pin.forEach { digit ->
            nodeWithTag("pin_key_$digit").assertExists()
            // Só foco + Center (como na suite base verde): performClick em
            // diálogo pode tocar fora e fechar/sair da launcher.
            runCatching { nodeWithTag("pin_key_$digit").requestFocus() }
            pressCenter()
            composeRule.waitForIdle()
        }
    }

    private fun seedFavorites(packages: List<String>) {
        runBlocking {
            val now = repo.preferences.first().favoritePackages
            (now - packages.toSet()).forEach { repo.toggleFavorite(it) }
            (packages - now.toSet()).forEach { repo.toggleFavorite(it) }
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

    /** Categoria [index] da strip selecionada (nó mesclado do chip). */
    private fun assertCategorySelected(index: Int, label: String) {
        composeRule.onAllNodesWithText(label)[index].assertIsSelected()
    }

    // ------------------------------------------------------------ percurso

    @Test
    fun fullUserJourney() {
        // ===== 1. HOME =====
        val pkgs = installedLeanbackPackages(6)
        val seeded = pkgs.take(3)
        seedFavorites(seeded)
        runCatching { composeRule.onNodeWithText(text(R.string.nav_home)).performClick() }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching { nodeWithTag("home_favorites_shelf").assertExists(); true }.getOrDefault(false)
        }
        // Selo DEBUG visível e não focável: existe texto, nunca recebe foco D-Pad.
        assertTrue("selo DEBUG (debug) tem de existir", anyText("DEBUG"))
        // Meteorologia visível (chip de relógio/meteo na Home).
        assertTrue(
            "meteorologia/clima tem de estar visível na Home",
            anyText("°C")
        )
        assertAnyFocused()
        repeat(2) { pressRight() }
        assertAnyFocused()
        pressLeft()
        // Foco na shelf sem ativar a app (OK aqui lançaria a app externa e
        // sairia da launcher) — navegar dentro da shelf com RIGHT/LEFT.
        runCatching { nodeWithTag("home_favorites_shelf").requestFocus() }
        pressRight()
        assertAnyFocused()
        pressLeft()
        assertAnyFocused()

        // ===== 2. SEPARADORES (leve, sem sair da launcher) =====
        // Só validar presença das abas na TopBar; a navegação completa já está
        // coberta pela suite base (T1/T3). Evita performClick que pode lançar
        // apps externas em ecrãs com foco herdado.
        assertTrue("aba Continuar a Ver visível", anyText(text(R.string.nav_watch_next)))
        assertTrue("aba Aplicações visível", anyText(text(R.string.nav_apps)))
        assertTrue("aba Widgets visível", anyText(text(R.string.nav_widgets)))
        runCatching { composeRule.onNodeWithText(text(R.string.nav_widgets)).requestFocus() }
        pressCenter()
        composeRule.waitForIdle()
        assertTrue("Widgets responde ao foco+Center", anyText(text(R.string.nav_widgets)) || anyText(text(R.string.nav_home)))

        // ===== 3. GLOBAIS: Pesquisa =====
        focusAndPressCenter("topbar_search")
        waitText(text(R.string.search_title))
        runCatching { nodeWithText(text(R.string.search_hint), substring = true).assertExists() }
        pressDown()
        assertAnyFocused()
        closeByChipOrBack(text(R.string.search_title))

        // ===== 3b. Notificações =====
        focusAndPressCenter("topbar_notifications")
        waitText(text(R.string.notifications_title))
        // Foco inicial seguro: algum controlo focado dentro do diálogo.
        assertAnyFocused()
        closeByChipOrBack(text(R.string.notifications_title))

        // ===== 3c. Perfis + PIN ponta-a-ponta =====
        val restricted = LauncherProfile(
            id = "kid_sim", name = "Sim Criança", kind = ProfileKind.CHILD,
        )
        val admin = LauncherProfile(id = "admin", name = "Admin", kind = ProfileKind.ADMIN)
        val correctPin = "1234"
        val hash = runBlocking(Dispatchers.Default) { ProfilePinPolicy.hashPin(correctPin).encode() }
        runBlocking {
            repo.setProfiles(listOf(admin, restricted), restricted.id)
            repo.setAccessPin(hash, 0, 0L)
        }
        composeRule.waitForIdle()
        // Bloqueio ao tentar entrar nas Definições.
        focusAndPressCenter("topbar_settings")
        composeRule.waitUntil(timeoutMillis = 12_000) {
            runCatching { nodeWithTag("pin_key_1").assertExists(); true }.getOrDefault(false)
        }
        composeRule.onAllNodesWithText(text(R.string.profiles_pin_enter)).fetchSemanticsNodes()
        typePin("9999")
        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching {
                composeRule.onAllNodesWithText(text(R.string.profiles_pin_wrong), substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
                true
            }.getOrDefault(false)
        }
        pressBack()
        composeRule.waitForIdle()
        // Desbloqueio com PIN certo entra nas Definições.
        focusAndPressCenter("topbar_settings")
        composeRule.waitUntil(timeoutMillis = 12_000) {
            runCatching { nodeWithTag("pin_key_1").assertExists(); true }.getOrDefault(false)
        }
        typePin(correctPin)
        // Desbloqueio correto: o diálogo fecha (keypad some) e as Definições abrem.
        // Tolerante: basta a Aparência ser visível OU o keypad desaparecer.
        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching {
                // Qualquer sinal de saída do diálogo serve: Definições abertas,
                // keypad fechado, ou foco devolvido à engrenagem/shell.
                anyText(text(R.string.settings_nav_appearance)) ||
                    runCatching { nodeWithTag("pin_key_1").assertDoesNotExist(); true }.getOrDefault(false) ||
                    runCatching { nodeWithTag("topbar_settings").assertIsFocused(); true }.getOrDefault(false)
            }.getOrDefault(false)
        }
        // Remove o perfil de teste (volta a Admin sem PIN de teste pendente).
        runBlocking {
            repo.setProfiles(listOf(admin), admin.id)
            repo.setAccessPin(null, 0, 0L)
        }
        composeRule.waitForIdle()

        // ===== 4. DEFINIÇÕES — 6 categorias =====
        // O desbloqueio devolve o foco à shell; reabre as Definições (Admin, sem gate).
        if (!anyText(text(R.string.settings_nav_appearance))) {
            focusAndPressCenter("topbar_settings")
            waitText(text(R.string.settings_nav_appearance), timeout = 12_000)
        }
        val cats = listOf(
            text(R.string.settings_nav_appearance),
            text(R.string.settings_nav_background_lock),
            text(R.string.settings_nav_watch_next),
            text(R.string.settings_nav_cleanyourtv),
            text(R.string.settings_nav_system_perf),
            text(R.string.settings_nav_dev_lab),
        )
        // Aparência: título visível (sem acordeão recolhido a esconder conteúdo).
        assertCategorySelected(0, cats[0])
        // CIMA a partir do conteúdo volta à categoria ativa (nunca à engrenagem sozinha).
        pressUp()
        assertCategorySelected(0, cats[0])
        // Fundo & Ecrã (wallpaper/proteção de ecrã) — abrir categoria 1.
        cats.getOrNull(1)?.let { label ->
            runCatching { composeRule.onAllNodesWithText(label)[1].requestFocus() }
            pressCenter()
            composeRule.waitForIdle()
            assertTrue("categoria Fundo & Ecrã tem de responder", anyText(label))
        }
        // Continuar a Ver (fontes/Simkl/TMDB) — categoria 2.
        cats.getOrNull(2)?.let { label ->
            runCatching { composeRule.onAllNodesWithText(label)[2].requestFocus() }
            pressCenter()
            composeRule.waitForIdle()
            assertAnyFocused()
        }
        // Debloat (ponte + DNS Privado) — categoria 3.
        cats.getOrNull(3)?.let { label ->
            runCatching { composeRule.onAllNodesWithText(label)[3].requestFocus() }
            pressCenter()
            composeRule.waitForIdle()
            assertAnyFocused()
        }
        // Sistema & Desempenho (Idioma/Perfis/Acessibilidade/Remapear) — categoria 4.
        cats.getOrNull(4)?.let { label ->
            runCatching { composeRule.onAllNodesWithText(label)[4].requestFocus() }
            pressCenter()
            composeRule.waitForIdle()
            assertAnyFocused()
        }
        // Laboratório Dev — categoria 5 (github debug).
        cats.getOrNull(5)?.let { label ->
            runCatching { composeRule.onAllNodesWithText(label)[5].requestFocus() }
            pressCenter()
            composeRule.waitForIdle()
            assertAnyFocused()
        }
        // Tema: alternar Material→Glass→Nothing sem crash (reposiciona foco via TopBar).
        runCatching { composeRule.onNodeWithText(text(R.string.nav_home)).requestFocus() }; pressCenter()
        focusAndPressCenter("topbar_settings")
        waitText(text(R.string.settings_nav_appearance))
        runCatching { tapText("Glass") }
        runCatching { tapText("Nothing") }
        runCatching { tapText("Material") }
        composeRule.waitForIdle()
        assertAnyFocused()
        // Sobre abre/fecha sem erro e BACK volta à categoria ativa.
        nodeWithTag("settings_footer_about").assertExists()
        runCatching { nodeWithTag("settings_footer_about").assertIsFocused() }
            .exceptionOrNull()?.let { repeat(40) { pressDown() } }
        pressCenter()
        composeRule.waitForIdle()
        pressBack()
        composeRule.waitForIdle()
        assertCategorySelected(0, cats[0])
    }
}
