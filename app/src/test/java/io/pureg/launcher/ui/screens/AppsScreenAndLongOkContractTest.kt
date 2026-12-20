package io.pureg.launcher.ui.screens

import io.pureg.launcher.feature.apps.AppCategory
import io.pureg.launcher.feature.apps.AppFolder
import io.pureg.launcher.feature.apps.AppFunctionalCategory
import io.pureg.launcher.feature.apps.AppsGridEntry
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.theme.PureGDesignProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun `AppsScreen implementa todos os 9 perfis, restauro de foco e contentType`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        for (profile in PureGDesignProfile.entries) {
            assertTrue(
                "AppsScreen tem de mapear o perfil ${profile.name}",
                src.contains("PureGDesignProfile.${profile.name}"),
            )
        }
        assertTrue(src.contains("apps_hidden_banner_format"))
        assertTrue(src.contains("OrganizerHiddenAppsIconButton"))
        assertTrue(src.contains("scheme.focusBorderWidth"))
        assertTrue(src.contains("scheme.selectedBorderWidth"))
        assertTrue(src.contains("scheme.focusScale"))
        // Fase 4: restauro de foco e estados vazios leves + contentType distinto
        assertTrue(src.contains("lastFocusedPackageName"))
        assertTrue(src.contains("restoreItemFocusRequester"))
        assertTrue(src.contains("AppsGridFocusPolicy.resolveFallbackPackage"))
        assertTrue(src.contains("AppsLightEmptyState("))
        assertTrue(src.contains("AppsGridFocusPolicy.entryContentType(entry)"))

        val folderUi = appFile("src/main/java/io/pureg/launcher/ui/components/AppFolderUi.kt").readText()
        assertTrue(folderUi.contains("contentType ="))
        assertTrue(folderUi.contains("onClosedFocusRequester"))
    }

    @Test
    fun `AppsGridFocusPolicy devolve app exata ou vizinho adjacente apos desinstalacao`() {
        val pkgs = listOf("pkg.a", "pkg.b", "pkg.c")
        assertEquals("pkg.b", AppsGridFocusPolicy.resolveFallbackPackage("pkg.b", 1, pkgs))
        // Item do meio removido -> índice 1 aponta para "pkg.d" (vizinho à direita)
        val afterMiddleRemoved = listOf("pkg.a", "pkg.d")
        assertEquals("pkg.d", AppsGridFocusPolicy.resolveFallbackPackage("pkg.b", 1, afterMiddleRemoved))
        // Último item removido -> reduz para último índice válido
        assertEquals("pkg.d", AppsGridFocusPolicy.resolveFallbackPackage("pkg.z", 4, afterMiddleRemoved))
        // Lista vazia ou sem foco prévio -> null
        assertNull(AppsGridFocusPolicy.resolveFallbackPackage("pkg.a", 0, emptyList()))
        assertNull(AppsGridFocusPolicy.resolveFallbackPackage(null, 0, pkgs))

        val sampleApp = InstalledApp(
            packageName = "pkg.a",
            activityName = "Main",
            label = "App A",
            installerPackageName = "com.android.vending",
            hasLeanbackLauncher = true,
            hasTvBanner = true,
            isSystemApp = false,
            category = AppCategory.PLAY_STORE,
            isFavorite = false,
            isHidden = false,
            functionalCategory = AppFunctionalCategory.STREAMING_TV,
        )
        val folderEntry = AppsGridEntry.FolderEntry(
            folder = AppFolder(id = "f1", name = "Folder", packageNames = listOf("pkg.a")),
            apps = listOf(sampleApp),
        )
        val appEntry = AppsGridEntry.AppEntry(sampleApp)
        assertEquals(AppsGridFocusPolicy.CONTENT_TYPE_FOLDER, AppsGridFocusPolicy.entryContentType(folderEntry))
        assertEquals(AppsGridFocusPolicy.CONTENT_TYPE_APP, AppsGridFocusPolicy.entryContentType(appEntry))
    }

    @Test
    fun `AppContextMenuDialog expoe fluxo completo OK Longo com restauro de foco em MainActivity`() {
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
        assertTrue(activitySrc.contains("appsItemRestoreFocusRequester"))
        assertTrue(activitySrc.contains("onClosedFocusRequester = appModalClosedFocusRequester"))
    }
}
