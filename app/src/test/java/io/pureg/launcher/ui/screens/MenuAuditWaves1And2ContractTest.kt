package io.pureg.launcher.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Contratos das Ondas 1 e 2 da auditoria de menus, modais, side sheets e definições:
 * - Bugs funcionais corrigidos (TopNavigationBar Glass, CleanYourTvCompanionDialog, SettingsScreen)
 * - Geometria adaptativa segura em 720p/1080p (RemoteRemap, Donation, NothingAppInfo, AppFolder, Settings)
 * - Scroll D-Pad, `verticalFadingEdges` dinâmico e retorno de foco (`onClosedFocusRequester`)
 * - Preservação do redesenho local de `GitHubUpdaterDialog`
 */
class MenuAuditWaves1And2ContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `bugs funcionais da Onda 1 corrigidos`() {
        val topBar = appFile("src/main/java/io/pureg/launcher/ui/navigation/TopNavigationBar.kt").readText()
        assertFalse(
            "TopNavigationBar Glass não pode passar notificationsFocusRequester raw",
            topBar.contains("notificationsFocusRequester = notificationsFocusRequester,"),
        )
        assertTrue(
            "TopNavigationBar Glass deve passar resolvedNotificationsRequester",
            topBar.contains("notificationsFocusRequester = resolvedNotificationsRequester,"),
        )

        val companion = appFile("src/github/java/io/pureg/launcher/feature/debloat/CleanYourTvCompanionUi.kt").readText()
        assertFalse(
            "CleanYourTvCompanionDialog não pode passar title = \"\" em Glass/Nothing",
            Regex("""\btitle\s*=\s*"",""").containsMatchIn(companion),
        )
        assertTrue(
            "CleanYourTvCompanionDialog deve passar dialogTitle em Glass/Nothing",
            companion.contains("title = dialogTitle,"),
        )

        val settings = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        val count = Regex("LaunchedEffect\\(selectedCategory\\)").findAll(settings).count()
        assertEquals(
            "SettingsScreen deve ter apenas um LaunchedEffect(selectedCategory) com guarda",
            1,
            count,
        )
    }

    @Test
    fun `geometria segura em 720p e 1080p nos modais e definicoes`() {
        val remap = appFile("src/main/java/io/pureg/launcher/ui/components/RemoteRemapDialog.kt").readText()
        assertFalse(remap.contains("min = 760.dp"))
        assertFalse(remap.contains("max = 500.dp"))
        assertFalse(remap.contains("min = 380.dp, max = 480.dp"))

        val donation = appFile("src/main/java/io/pureg/launcher/ui/about/DonationDialog.kt").readText()
        assertFalse(donation.contains("min = 580.dp"))
        assertFalse(donation.contains(".size(204.dp)"))

        val nothingInfo = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingAppInfo.kt").readText()
        assertFalse(nothingInfo.contains(".width(680.dp)"))
        assertTrue(nothingInfo.contains("widthIn(max = 680.dp)"))

        val appFolder = appFile("src/main/java/io/pureg/launcher/ui/components/AppFolderUi.kt").readText()
        assertFalse(appFolder.contains("min = 520.dp"))
        assertTrue(appFolder.contains("PureGTvDialog(onDismissRequest = { close() })"))

        val nothingOnboarding = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingOnboarding.kt").readText()
        assertTrue(nothingOnboarding.contains("if (isCompactHeight) 56.sp else 96.sp"))
        assertTrue(nothingOnboarding.contains("verticalScroll(leftColumnScrollState)"))

        val glassSettings = appFile("src/main/java/io/pureg/launcher/ui/themes/glass/GlassSettingsScreen.kt").readText()
        assertTrue(glassSettings.contains("val railWidth = if (isCompactWidth) 220.dp else 244.dp"))
        assertTrue(glassSettings.contains("val paneGap = 16.dp"))
        assertTrue(glassSettings.contains("val panelRadius = 26.dp"))
        assertTrue(glassSettings.contains("LocalSettingsCategoryTabsOnTop provides false"))
        assertTrue(glassSettings.contains("LocalSettingsInlineSubpaneOpen provides isInlineSubpaneOpen"))
        assertTrue(glassSettings.contains("canFocus = !isInlineSubpaneOpen"))
        assertTrue(glassSettings.contains("canScrollBackward"))
        assertFalse(glassSettings.contains("settingsPreviewCard"))
        assertFalse(glassSettings.contains("Pré-visualização"))

        val materialSettings = appFile("src/main/java/io/pureg/launcher/ui/themes/material/MaterialSettingsScreen.kt").readText()
        assertTrue(materialSettings.contains("val railWidth = if (isCompactWidth) 188.dp else 272.dp"))
        assertTrue(materialSettings.contains("canScrollBackward"))

        val nothingSettings = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingSettingsScreen.kt").readText()
        assertTrue(nothingSettings.contains("nothing_settings_footer_nav"))
        assertTrue(nothingSettings.contains("canScrollBackward"))
    }

    @Test
    fun `scroll DPad sem reflow e preservacao do modal OTA`() {
        val personal = appFile("src/main/java/io/pureg/launcher/ui/components/PersonalMessageDialogs.kt").readText()
        assertTrue(personal.contains("bodyFocusRequester"))
        assertTrue(personal.contains("72.dp.roundToPx()"))
        assertTrue(personal.contains("onClosedFocusRequester: FocusRequester? = null"))

        val disclosure = appFile("src/main/java/io/pureg/launcher/ui/components/AccessibilityDisclosureDialog.kt").readText()
        assertTrue(disclosure.contains("footerContent = disclosureFooter"))
        assertTrue(disclosure.contains("bodyFocusRequester"))
        assertTrue(disclosure.contains("72.dp.roundToPx()"))

        val privacy = appFile("src/main/java/io/pureg/launcher/ui/about/PrivacyPolicyDialog.kt").readText()
        assertFalse(privacy.contains("padding(horizontal = if (isBodyFocused) 8.dp else 0.dp"))
        assertTrue(privacy.contains("110.dp.roundToPx()"))

        val updater = appFile("src/github/java/io/pureg/launcher/ui/components/GitHubUpdaterDialog.kt").readText()
        assertTrue(updater.contains("UpdaterInstallPermissionCard"))
        assertTrue(updater.contains("UpdaterReleaseNotesCard"))
        assertFalse(updater.contains("showAdvancedConfig"))
        assertTrue(updater.contains("72.dp.roundToPx()"))

        val onboarding = appFile("src/main/java/io/pureg/launcher/ui/components/OnboardingSetupDialog.kt").readText()
        assertTrue(onboarding.contains("onClosedFocusRequester = remapButtonFocusRequester"))
    }

    @Test
    fun `reorganizacao das definicoes e reset de scroll nos 3 temas`() {
        val settings = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        assertTrue(settings.contains("detailScrollState.scrollTo(0)"))
        assertFalse(settings.contains("onWatchNextBackdropEdgeToEdgeToggle"))
        assertTrue(settings.contains("MaterialSettingsSplitView("))
        assertTrue(settings.contains("GlassSettingsScreen("))
        assertTrue(settings.contains("NothingSettingsScreen("))

        val appearance = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/AppearanceSettingsPane.kt").readText()
        assertTrue(appearance.contains("settings_expressive_focus_scale_title"))
        assertFalse(appearance.contains("settings_personal_message_title"))

        val wallpaperSettings = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/WallpaperSettingsScreen.kt").readText()
        assertTrue(
            "Fundo Estático Base deve ser exibido apenas quando Wallpaper Dinâmico estiver desligado",
            wallpaperSettings.contains("if (!uiState.isEnabled) {\n            staticWallpaperSlot()\n        }"),
        )

        val wallpaperPane = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/WallpaperLockSettingsPane.kt").readText()
        assertTrue(wallpaperPane.contains("settings_weather_section_title"))
        assertTrue(wallpaperPane.contains("showWeatherSection = false"))
        val dreamSysIdx = wallpaperPane.indexOf("screensaver_open_system_settings")
        val dreamPreviewIdx = wallpaperPane.indexOf("screensaver_preview")
        assertTrue(dreamSysIdx >= 0 && dreamPreviewIdx > dreamSysIdx)
        assertTrue(wallpaperPane.contains("SystemIntentHelper.openDreamSettings(context)"))

        val watchNextPane = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/WatchNextSettingsPane.kt").readText()
        assertFalse(watchNextPane.contains("settings_watch_next_backdrop_edge_to_edge_title"))
        assertTrue(watchNextPane.contains("settings_acc_wn_metadata_title"))
        assertTrue(watchNextPane.contains("settings_tmdb_token_title"))

        val generalPane = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/GeneralSystemSettingsPane.kt").readText()
        assertTrue(generalPane.contains("settings_restore_stock_title"))
        assertFalse(generalPane.contains("settings_acc_motion_title"))
        assertFalse(generalPane.contains("settings_expressive_focus_scale_title"))
        assertFalse(generalPane.contains("home_button_restricted_tip_title"))
        assertFalse(generalPane.contains("home_button_open_app_details"))

        val advancedPane = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/AdvancedAboutSettingsPane.kt").readText()
        assertTrue(advancedPane.contains("settings_acc_ram_title"))
        assertTrue(advancedPane.contains("settings_integrations_maintenance_title"))
        assertTrue(advancedPane.contains("settings_personal_message_title"))
        assertTrue(advancedPane.contains("settings_updates_section_title"))
        assertTrue(advancedPane.contains("settings_about_privacy_credits_title"))
    }
}
