package io.pureg.launcher.ui.screens

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4AContractTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun `Info da App herda tema e desinstala via ACTION_DELETE padrao`() {
        val dialog = readSource("ui/components/AppInfoDialog.kt")
        assertTrue(dialog.contains("LocalPureGVisualScheme.current"))
        assertTrue(dialog.contains("MaterialAppInfoSheet("))
        assertTrue(dialog.contains("GlassAppInfoSheet("))
        assertTrue(dialog.contains("NothingAppInfoSheet("))
        val matSheet = readSource("ui/themes/material/MaterialOverlays.kt")
        assertTrue(matSheet.contains("scheme.itemFocusedBg"))
        assertTrue(matSheet.contains("app_info_uninstall_confirm_title"))
        val helper = readSource("feature/apps/AppLaunchHelper.kt")
        assertTrue(helper.contains("Intent(Intent.ACTION_DELETE"))
        val main = readSource("MainActivity.kt")
        assertTrue(main.contains("AppInfoDialog("))
        assertTrue(main.contains("AppLaunchHelper.requestUninstall"))
    }

    @Test
    fun `estados vazios tematicos offline historico favoritos existem`() {
        val empty = readSource("ui/components/EmptyStates.kt")
        assertTrue(empty.contains("fun OfflineEmptyState("))
        assertTrue(empty.contains("fun HistoryEmptyState("))
        assertTrue(empty.contains("fun FavoritesEmptyState("))
        assertTrue(empty.contains("LocalPureGVisualScheme.current"))
        assertTrue(empty.contains("empty_offline_retry"))
        assertTrue(empty.contains("empty_history_browse"))
        assertTrue(empty.contains("empty_favorites_browse"))
        val home = readSource("ui/screens/HomeScreen.kt")
        assertTrue("Inicio usa vazio de favoritos tematico", home.contains("FavoritesEmptyState("))
    }

    @Test
    fun `rotulo de app nao trunca com reticencias`() {
        val card = readSource("ui/components/PureGAppIconCard.kt")
        assertFalse(card.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue(card.contains("TextOverflow.Visible"))
        val menu = readSource("ui/components/AppContextMenuDialog.kt")
        assertFalse(menu.contains("overflow = TextOverflow.Ellipsis"))
    }

    @Test
    fun `BACK em Aplicacoes Ocultas e isolamento playStore preservados`() {
        val apps = readSource("ui/screens/AppsScreen.kt")
        assertTrue(apps.contains("BackHandler") || apps.contains("KEYCODE_BACK") || apps.contains("previousShowHiddenEmpty"))
        val onboarding = readSource("ui/components/OnboardingSetupDialog.kt")
        listOf("CleanYourTV", "LocalDnsVpn", "GitHubUpdater").forEach { term ->
            assertFalse("onboarding sem $term", onboarding.contains(term, ignoreCase = true))
        }
        val info = readSource("ui/components/AppInfoDialog.kt")
        listOf("CleanYourTV", "LocalDnsVpn", "GitHubUpdater", "doacao", "donation").forEach { term ->
            assertFalse("InfoApp sem $term", info.contains(term, ignoreCase = true))
        }
    }
}
