package io.pureg.launcher.ui.screens

import io.pureg.launcher.ui.theme.PureGDesignProfile
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppsScreenAndLongOkContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `AppsScreen implementa todos os 9 perfis e preserva contratos de foco e ocultas`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        for (profile in PureGDesignProfile.entries) {
            assertTrue(
                "AppsScreen tem de mapear o perfil ${profile.name}",
                src.contains("PureGDesignProfile.${profile.name}"),
            )
        }
        assertTrue(src.contains("apps_hidden_banner_format"))
        assertTrue(src.contains("apps_sort_label"))
        assertTrue(src.contains("scheme.focusBorderWidth"))
        assertTrue(src.contains("scheme.selectedBorderWidth"))
        assertTrue(src.contains("scheme.focusScale"))
    }

    @Test
    fun `AppContextMenuDialog expoe fluxo completo OK Longo ligado ao tema ativo`() {
        val dialogSrc = appFile("src/main/java/io/pureg/launcher/ui/components/AppContextMenuDialog.kt").readText()
        val activitySrc = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()

        assertTrue(dialogSrc.contains("app_menu_open"))
        assertTrue(dialogSrc.contains("app_menu_add_favorite"))
        assertTrue(dialogSrc.contains("app_menu_move"))
        assertTrue(dialogSrc.contains("app_menu_move_to_folder"))
        assertTrue(dialogSrc.contains("app_menu_hide"))
        assertTrue(dialogSrc.contains("app_menu_info"))
        assertTrue(dialogSrc.contains("app_menu_uninstall"))
        assertTrue(dialogSrc.contains("LocalPureGVisualScheme.current"))
        assertTrue(activitySrc.contains("onOpenApp ="))
        assertTrue(activitySrc.contains("onOpenAppInfo ="))
    }
}
