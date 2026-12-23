package io.pureg.launcher.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Contratos das Ondas 1 e 2 da auditoria de menus, modais, side sheets e definições:
 * - Bugs funcionais corrigidos (TopNavigationBar Glass, CleanYourTvCompanionDialog, SettingsScreen)
 * - Geometria adaptativa segura em 720p/1080p (RemoteRemap, Donation, NothingAppInfo, AppFolder, Simkl, Settings)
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

        val simkl = appFile("src/main/java/io/pureg/launcher/ui/components/SimklPinDialog.kt").readText()
        assertTrue(simkl.contains("footerContent = simklPinFooter"))

        val nothingOnboarding = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingOnboarding.kt").readText()
        assertTrue(nothingOnboarding.contains("if (isCompactHeight) 56.sp else 96.sp"))
        assertTrue(nothingOnboarding.contains("verticalScroll(leftColumnScrollState)"))

        val glassSettings = appFile("src/main/java/io/pureg/launcher/ui/themes/glass/GlassSettingsScreen.kt").readText()
        assertTrue(glassSettings.contains("val railWidth = if (isCompactWidth) 184.dp else 264.dp"))
        assertTrue(glassSettings.contains("canScrollBackward"))

        val materialSettings = appFile("src/main/java/io/pureg/launcher/ui/themes/material/MaterialSettingsScreen.kt").readText()
        assertTrue(materialSettings.contains("val railWidth = if (isCompactWidth) 188.dp else 288.dp"))
        assertTrue(materialSettings.contains("canScrollBackward"))

        val nothingSettings = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingSettingsScreen.kt").readText()
        assertTrue(nothingSettings.contains("val railWidth = if (isCompactWidth) 180.dp else 272.dp"))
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
}
