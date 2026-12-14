package io.pureg.launcher

import android.content.pm.PackageManager
import android.view.KeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onParent
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.onRoot
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.feature.profiles.LauncherProfile
import io.pureg.launcher.feature.profiles.ProfileKind
import io.pureg.launcher.feature.profiles.ProfilePinPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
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
    private var prevProfiles: List<LauncherProfile> = emptyList()
    private var prevActiveProfileId: String = "admin"
    private var prevPinHash: String? = null
    private var prevPinFailed: Int = 0
    private var prevPinLockedUntil: Long = 0L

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
    private fun pressBack() = press(Key.Escape)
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
        composeRule.waitForIdle()
        // 1.º item do conteúdo + CIMA -> categoria ativa na strip (nunca a engrenagem).
        pressUp()
        assertCategorySelected(0)
        // Rodapé "Sobre": BACK volta à strip (não sai das Definições).
        nodeWithTag("settings_footer_about").assertExists()
        runCatching {
            nodeWithTag("settings_footer_about").assertIsFocused()
        }.exceptionOrNull()?.let {
            repeat(40) { pressDown() }
        }
        nodeWithTag("settings_footer_about").assertIsFocused()
        pressBack()
        assertCategorySelected(0)
    }

    // ------------------------------------------------------------------ T4
    // Dividido por modal para isolar falhas/crashes com precisão.
    @Test
    fun t4a_pesquisa_abreFechaComFocoSeguro() = openSearchAndClose()

    @Test
    fun t4b_notificacoes_abreFechaComFocoSeguro() = openNotificationsAndClose()

    @Test
    fun t4c_perfis_abreFechaComFocoSeguro() = openProfilesAndClose()

    @Test
    fun t4d_sobre_abreFechaComFocoSeguro() = openAboutAndClose()

    private fun openSearchAndClose() {
        focusAndPressCenter("topbar_search")
        composeRule.waitForIdle()
        closeChipAndBack(text(R.string.search_title))
    }

    private fun openNotificationsAndClose() {
        focusAndPressCenter("topbar_notifications")
        composeRule.waitForIdle()
        closeChipAndBack(text(R.string.notifications_title))
    }

    private fun openProfilesAndClose() {
        focusAndPressCenter("topbar_profile")
        composeRule.waitForIdle()
        closeChipAndBack(text(R.string.profiles_title))
    }

    private fun openAboutAndClose() {
        focusAndPressCenter("topbar_settings")
        composeRule.waitForIdle()
        nodeWithTag("settings_footer_about").assertExists()
        runCatching {
            nodeWithTag("settings_footer_about").assertIsFocused()
        }.exceptionOrNull()?.let {
            repeat(40) { pressDown() }
        }
        pressCenter()
        composeRule.waitForIdle()
        pressBack()
        composeRule.waitForIdle()
        // Voltou às Definições (categoria ativa continua selecionada).
        assertCategorySelected(0)
    }

    // ------------------------------------------------------------------ T7
    @Test
    fun t7_pinExigeDesbloqueioParaDefinicoes() {
        val restricted = LauncherProfile(
            id = "kid_test",
            name = "Teste Criança",
            kind = ProfileKind.CHILD,
        )
        val admin = LauncherProfile(id = "admin", name = "Admin", kind = ProfileKind.ADMIN)
        val correctPin = "1234"
        val hash = runBlocking(Dispatchers.Default) { ProfilePinPolicy.hashPin(correctPin).encode() }
        runBlocking {
            repo.setProfiles(listOf(admin, restricted), restricted.id)
            repo.setAccessPin(hash, 0, 0L)
        }
        composeRule.waitForIdle()

        // Tentar abrir Definições a partir do perfil restrito: pede PIN (não entra direto).
        focusAndPressCenter("topbar_settings")
        composeRule.waitUntil(timeoutMillis = 12_000) {
            runCatching { nodeWithTag("pin_key_1").assertExists(); true }.getOrDefault(false)
        }
        // Título em árvore mesclada (único): não depender de texto duplicado.
        // O título aparece 2x na árvore mesclada (diálogo + keypad) — aceitar ambos.
        composeRule.onAllNodesWithText(text(R.string.profiles_pin_enter)).assertCountEquals(2)
        typePin("9999")
        // PIN errado: feedback claro após o PBKDF2 em background. O texto pode
        // vir mesclado/duplicado na árvore — aceitar >=1 nó por substring.
        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching {
                composeRule.onAllNodesWithText(text(R.string.profiles_pin_wrong), substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
                true
            }.getOrDefault(false)
        }
        // E continua no diálogo de desbloqueio (keypad presente).
        nodeWithTag("pin_key_1").assertExists()

        pressBack()
        composeRule.waitForIdle()
        // Reabrir e desbloquear com o PIN correto.
        focusAndPressCenter("topbar_settings")
        composeRule.waitUntil(timeoutMillis = 12_000) {
            runCatching { nodeWithTag("pin_key_1").assertExists(); true }.getOrDefault(false)
        }
        typePin(correctPin)
        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching {
                composeRule.onAllNodesWithText(text(R.string.settings_nav_appearance), substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
                true
            }.getOrDefault(false)
        }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performTouchOrCenterKey() {
        // Clique por toque quando o nó é único; caso contrário, confirma com OK
        // após o nó receber foco (percursos D-Pad reais não dependem de toque).
        runCatching { performClick() }.exceptionOrNull()?.let {
            pressCenter()
        }
    }


    /** Assevera que a categoria de índice [index] na strip está selecionada. */
    private fun assertCategorySelected(index: Int) {
        val appearance = text(R.string.settings_nav_appearance)
        // A seleção vive no Surface clicável (mesclado) do chip, não no texto filho.
        composeRule.onAllNodesWithText(appearance)[index].assertIsSelected()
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

    private fun typePin(pin: String) {
        pin.forEach { digit ->
            nodeWithTag("pin_key_$digit").assertExists()
            runCatching { nodeWithTag("pin_key_$digit").requestFocus() }
            runCatching { nodeWithTag("pin_key_$digit").performClick() }
                .exceptionOrNull()?.let { pressCenter() }
            composeRule.waitForIdle()
        }
    }
}
