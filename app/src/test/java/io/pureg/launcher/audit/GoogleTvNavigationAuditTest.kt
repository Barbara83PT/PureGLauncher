package io.pureg.launcher.audit

import io.pureg.launcher.ScreensaverBackKeyDecision
import io.pureg.launcher.ScreensaverBackKeyInterceptor
import io.pureg.launcher.ui.components.DpadConfirmKeyGuard
import io.pureg.launcher.ui.components.DpadKeyAction
import io.pureg.launcher.ui.screens.AppsGridFocusPolicy
import io.pureg.launcher.ui.screens.HomeFavoritesFocusPolicy
import io.pureg.launcher.ui.screens.SettingsBackAction
import io.pureg.launcher.ui.screens.SettingsBackPolicy
import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Auditoria global das 6 regras de navegação Google TV / LauncherX nos 3 temas
 * (Material, Glass e Nothing):
 * 1. Hierarquia espacial estrita (TopBar ↔ submenus);
 * 2. Memória de foco real (aba ativa na TopBar, favorito/app/item de origem);
 * 3. Pilha BACK determinística;
 * 4. Contenção de fronteiras e bloqueio de fundo com overlays;
 * 5. Isolamento de KeyDown / KeyUp e Long-Press;
 * 6. Semântica Google TV consistente.
 */
class GoogleTvNavigationAuditTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun `memoria de foco de favoritas restaura app de origem ou primeira valida`() {
        val favs = listOf("pkg.a", "pkg.b", "pkg.c", "pkg.d")
        assertEquals("pkg.c", HomeFavoritesFocusPolicy.resolveRestorePackage("pkg.c", favs))
        assertEquals("pkg.a", HomeFavoritesFocusPolicy.resolveRestorePackage("pkg.removida", favs))
        assertEquals("pkg.a", HomeFavoritesFocusPolicy.resolveRestorePackage(null, favs))
        assertNull(HomeFavoritesFocusPolicy.resolveRestorePackage("pkg.a", emptyList()))
    }

    @Test
    fun `MainActivity bloqueia foco de fundo e TopBar com qualquer overlay e separa restore de home`() {
        val main = readSource("MainActivity.kt")
        assertTrue(
            "MainActivity bloqueia foco da shell e da TopBar com blockBackgroundFocus",
            main.contains("val blockBackgroundFocus = isScreensaverActive ||") &&
                main.contains("showHomeCityPicker ||") &&
                main.contains("hasExternalModalOverlay ||") &&
                main.contains("homeLocalModalActive ||") &&
                main.contains("appsLocalModalActive") &&
                main.contains("canFocus = !blockBackgroundFocus"),
        )
        assertTrue(
            "MainActivity separa homeItemRestoreFocusRequester (1a fav) de homeModalRestoreFocusRequester (item de origem)",
            main.contains("val homeModalRestoreFocusRequester = remember { FocusRequester() }") &&
                main.contains("restoreFavoriteFocusRequester = homeModalRestoreFocusRequester"),
        )
        assertTrue(
            "MainActivity passa aba ativa como topBarFocusRequester em WatchNext, Apps e Settings",
            main.contains("topBarTabFocusRequesters.getValue(LauncherDestination.WATCH_NEXT)") &&
                main.contains("topBarTabFocusRequesters.getValue(LauncherDestination.APPS)") &&
                main.contains("val settingsIconFocusRequester = topBarTabFocusRequesters.getValue(LauncherDestination.SETTINGS)"),
        )
        assertTrue(
            "MainActivity protege contra 2o BACK fantasma após fechar o protetor de ecrã",
            main.contains("lastScreensaverCloseUptimeMs") &&
                main.contains("maxOf(lastSettingsCloseUptimeMs, lastScreensaverCloseUptimeMs)"),
        )
    }

    @Test
    fun `HomeScreen e variantes tem memoria de foco e contencao horizontal`() {
        val home = readSource("ui/screens/HomeScreen.kt")
        val material = readSource("ui/themes/material/MaterialHomeFavorites.kt")
        val glass = readSource("ui/themes/glass/GlassHomeCinematic.kt")

        assertTrue(home.contains("restoreFavoriteFocusRequester"))
        assertTrue(home.contains("manageFavoritesFocusRequester"))
        assertTrue(home.contains("end = FocusRequester.Cancel"))
        assertTrue(material.contains("restoreFavoritePackage") && material.contains("onFavoriteFocused"))
        assertTrue(glass.contains("restoreFavoritePackage") && glass.contains("onFavoriteFocused"))
    }

    @Test
    fun `WatchNext nos 3 temas tem memoria de foco por prateleira e fronteiras Cancel`() {
        val materialWn = readSource("ui/themes/material/MaterialWatchNext.kt")
        val glassWn = readSource("ui/themes/glass/GlassWatchNext.kt")
        val nothingWn = readSource("ui/themes/nothing/NothingWatchNext.kt")
        val screenWn = readSource("ui/screens/WatchNextScreen.kt")

        listOf(
            "MaterialWatchNext" to materialWn,
            "GlassWatchNext" to glassWn,
            "NothingWatchNext" to nothingWn,
        ).forEach { (name, src) ->
            assertTrue("$name memoriza o último item focado por prateleira", src.contains("lastFocusedIndexByShelf"))
            assertTrue("$name contém limites horizontais com FocusRequester.Cancel", src.contains("FocusRequester.Cancel"))
        }
        assertTrue(
            "NothingWatchNext bloqueia down na última linha",
            nothingWn.contains("if (itemIdx == shelfItems.lastIndex)") && nothingWn.contains("down = FocusRequester.Cancel"),
        )
        assertTrue(
            "WatchNext estados vazio/permissão/restrito recebem upFocusRequester",
            screenWn.split("upFocusRequester = topActionsFocusRequester ?: topBarFocusRequester").size - 1 >= 3,
        )
    }

    @Test
    fun `AppsScreen protege fronteiras em todas as grelhas e memoria na faixa de favoritas Glass`() {
        val apps = readSource("ui/screens/AppsScreen.kt")
        assertTrue(apps.contains("lastFocusedInGlassFavStrip"))
        assertTrue(apps.contains("if (tIdx == 0)"))
        assertTrue(apps.contains("glassLastRowStart"))
        assertTrue(apps.contains("dotLastRowStart"))
        assertTrue(apps.contains("filtLastRowStart"))
        assertTrue(apps.contains("hiddenLastRowStart"))
        assertEquals(
            "b",
            AppsGridFocusPolicy.resolveFallbackPackage("x", 1, listOf("a", "b", "c")),
        )
    }

    @Test
    fun `SettingsScreen restaura foco no cartao de origem dos dialogos e Nothing confirma debounce no clique`() {
        val settings = readSource("ui/screens/SettingsScreen.kt")
        listOf(
            "aboutAnchorFocusRequester",
            "customPhotoQrAnchorFocusRequester",
            "cityAnchorFocusRequester",
            "tmdbAnchorFocusRequester",
            "languageAnchorFocusRequester",
            "homeButtonAnchorFocusRequester",
            "remoteRemapAnchorFocusRequester",
            "restoreStockAnchorFocusRequester",
            "personalMessageUrlAnchorFocusRequester",
        ).forEach { anchor ->
            assertTrue("SettingsScreen deve definir e usar $anchor", settings.contains(anchor))
        }
        assertTrue(
            "SettingsScreen fecha subpainel inline pelo método unificado closeInlineUpdaterPane",
            settings.contains("closeInlineUpdaterPane()"),
        )
        assertTrue(
            "NothingSettingsScreen confirma imediatamente a categoria no OK via categoryDebouncer.confirmNow",
            readSource("ui/themes/nothing/NothingSettingsScreen.kt").contains("categoryDebouncer.confirmNow { onSelectCategory(category) }"),
        )
        assertEquals(
            SettingsBackAction.FocusSidebar,
            SettingsBackPolicy.resolve(isRightPanelFocused = true, hasModalOpen = false, hasPendingThemeSwitch = false),
        )
        assertEquals(
            SettingsBackAction.ExitToHome,
            SettingsBackPolicy.resolve(isRightPanelFocused = false, hasModalOpen = false, hasPendingThemeSwitch = false),
        )
    }

    @Test
    fun `AppInfo nos 3 temas e Screensaver isolam KeyDown KeyUp e repeatCount`() {
        listOf(
            "ui/themes/material/MaterialOverlays.kt",
            "ui/themes/glass/GlassAppMenus.kt",
            "ui/themes/nothing/NothingAppInfo.kt",
        ).forEach { path ->
            assertTrue("$path deve usar DpadConfirmKeyGuard", readSource(path).contains("DpadConfirmKeyGuard"))
        }
        val screensaver = readSource("ui/components/PureGScreensaverOverlay.kt")
        assertTrue(
            "PureGScreensaverOverlay exige repeatCount == 0, consome KeyUp de BACK, faz retry de foco real e usa BackHandler",
            screensaver.contains("event.nativeKeyEvent.repeatCount == 0") &&
                screensaver.contains("keyCode == KeyEvent.KEYCODE_BACK && event.type == KeyEventType.KeyUp") &&
                screensaver.contains("BackHandler(enabled = !useDialog)") &&
                screensaver.contains("hostView.requestFocus()") &&
                screensaver.contains("overlayHasFocus"),
        )
        val guard = DpadConfirmKeyGuard()
        assertTrue(
            "KeyUp órfão de OK deve ser consumido ao abrir diálogo",
            guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Up, repeatCount = 0),
        )
        assertFalse(
            "Novo KeyDown limpo de OK dentro do diálogo deve ser aceite",
            guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Down, repeatCount = 0),
        )
        assertFalse(
            "KeyUp correspondente ao novo KeyDown dentro do diálogo deve ser aceite",
            guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Up, repeatCount = 0),
        )
    }

    @Test
    fun `MainActivity dispatchKeyEvent fecha protetor in-window com 1x BACK ou ESCAPE e protege repeat e ACTION_UP`() {
        val main = readSource("MainActivity.kt")
        assertTrue(
            "MainActivity deve intercetar BACK/ESCAPE em dispatchKeyEvent para protetor in-window",
            main.contains("override fun dispatchKeyEvent(event: KeyEvent): Boolean") &&
                main.contains("screensaverBackKeyInterceptor.onKeyEvent(") &&
                main.contains("isInWindowScreensaverActive = false") &&
                main.contains("screensaverBackKeyInterceptor.reset()"),
        )
        assertTrue(
            "SettingsScreen deve restaurar foco no cartão de origem screensaverPreviewAnchorFocusRequester",
            readSource("ui/screens/SettingsScreen.kt").contains("screensaverPreviewAnchorFocusRequester") &&
                readSource("ui/screens/settings/WallpaperLockSettingsPane.kt").contains("screensaverPreviewAnchorFocusRequester"),
        )

        val interceptor = ScreensaverBackKeyInterceptor()

        // Modo inativo ou diálogo separado: deixa passar.
        assertEquals(
            ScreensaverBackKeyDecision.PASS_THROUGH,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, repeatCount = 0, isInWindowScreensaverActive = false),
        )
        assertEquals(
            ScreensaverBackKeyDecision.PASS_THROUGH,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.ACTION_DOWN, repeatCount = 0, isInWindowScreensaverActive = true),
        )

        // Guarda contra repeatCount > 0 e ACTION_UP órfão com protetor ativo.
        assertEquals(
            ScreensaverBackKeyDecision.CONSUME_ONLY,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, repeatCount = 1, isInWindowScreensaverActive = true),
        )
        assertEquals(
            ScreensaverBackKeyDecision.CONSUME_ONLY,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_UP, repeatCount = 0, isInWindowScreensaverActive = true),
        )

        // 1× BACK fecha imediatamente no ACTION_DOWN (repeatCount == 0), consome repetições e ACTION_UP mesmo após fechar.
        assertEquals(
            ScreensaverBackKeyDecision.DISMISS_AND_CONSUME,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, repeatCount = 0, isInWindowScreensaverActive = true),
        )
        assertEquals(
            ScreensaverBackKeyDecision.CONSUME_ONLY,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, repeatCount = 1, isInWindowScreensaverActive = false),
        )
        assertEquals(
            ScreensaverBackKeyDecision.CONSUME_ONLY,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_UP, repeatCount = 0, isInWindowScreensaverActive = false),
        )
        // Próximo BACK no Início já passa normalmente.
        assertEquals(
            ScreensaverBackKeyDecision.PASS_THROUGH,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, repeatCount = 0, isInWindowScreensaverActive = false),
        )

        // 1× ESCAPE tem o mesmo comportamento.
        assertEquals(
            ScreensaverBackKeyDecision.DISMISS_AND_CONSUME,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_ESCAPE, KeyEvent.ACTION_DOWN, repeatCount = 0, isInWindowScreensaverActive = true),
        )
        assertEquals(
            ScreensaverBackKeyDecision.CONSUME_ONLY,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_ESCAPE, KeyEvent.ACTION_UP, repeatCount = 0, isInWindowScreensaverActive = false),
        )
        assertEquals(
            ScreensaverBackKeyDecision.PASS_THROUGH,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_ESCAPE, KeyEvent.ACTION_DOWN, repeatCount = 0, isInWindowScreensaverActive = false),
        )

        // reset() liberta estado preso caso ACTION_UP se perca em onPause.
        assertEquals(
            ScreensaverBackKeyDecision.DISMISS_AND_CONSUME,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, repeatCount = 0, isInWindowScreensaverActive = true),
        )
        interceptor.reset()
        assertEquals(
            ScreensaverBackKeyDecision.PASS_THROUGH,
            interceptor.onKeyEvent(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, repeatCount = 0, isInWindowScreensaverActive = false),
        )

        // No Início sem modais: 1× BACK abre o protetor no ACTION_DOWN (repeatCount == 0) e consome ACTION_UP.
        assertEquals(
            ScreensaverBackKeyDecision.CONSUME_ONLY,
            interceptor.onKeyEvent(
                KeyEvent.KEYCODE_BACK,
                KeyEvent.ACTION_DOWN,
                repeatCount = 1,
                isInWindowScreensaverActive = false,
                canOpenFromHomeBack = true,
            ),
        )
        assertEquals(
            ScreensaverBackKeyDecision.OPEN_AND_CONSUME,
            interceptor.onKeyEvent(
                KeyEvent.KEYCODE_BACK,
                KeyEvent.ACTION_DOWN,
                repeatCount = 0,
                isInWindowScreensaverActive = false,
                canOpenFromHomeBack = true,
            ),
        )
        // Mesmo que o protetor já esteja ativo quando chega o ACTION_UP da abertura, ele é consumido e NÃO fecha!
        assertEquals(
            ScreensaverBackKeyDecision.CONSUME_ONLY,
            interceptor.onKeyEvent(
                KeyEvent.KEYCODE_BACK,
                KeyEvent.ACTION_UP,
                repeatCount = 0,
                isInWindowScreensaverActive = true,
                canOpenFromHomeBack = false,
            ),
        )
        // Próximo 1× BACK fecha imediatamente o protetor.
        assertEquals(
            ScreensaverBackKeyDecision.DISMISS_AND_CONSUME,
            interceptor.onKeyEvent(
                KeyEvent.KEYCODE_BACK,
                KeyEvent.ACTION_DOWN,
                repeatCount = 0,
                isInWindowScreensaverActive = true,
                canOpenFromHomeBack = false,
            ),
        )
        assertEquals(
            ScreensaverBackKeyDecision.CONSUME_ONLY,
            interceptor.onKeyEvent(
                KeyEvent.KEYCODE_BACK,
                KeyEvent.ACTION_UP,
                repeatCount = 0,
                isInWindowScreensaverActive = false,
                canOpenFromHomeBack = true,
            ),
        )
    }
}
