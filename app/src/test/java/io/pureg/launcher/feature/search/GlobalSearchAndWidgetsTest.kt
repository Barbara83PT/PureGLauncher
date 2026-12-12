package io.pureg.launcher.feature.search

import io.pureg.launcher.BuildConfig
import io.pureg.launcher.feature.apps.AppCategory
import io.pureg.launcher.feature.apps.AppFunctionalCategory
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.watchnext.WatchNextOrigin
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.widgets.BuiltinWidgetId
import io.pureg.launcher.feature.widgets.WidgetLayoutPolicy
import io.pureg.launcher.feature.widgets.WidgetSize
import io.pureg.launcher.ui.navigation.SettingsSection
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalSearchAndWidgetsTest {

    private fun app(label: String, pkg: String, hidden: Boolean = false) = InstalledApp(
        packageName = pkg,
        activityName = ".MainActivity",
        label = label,
        installerPackageName = null,
        hasLeanbackLauncher = true,
        hasTvBanner = false,
        isSystemApp = false,
        category = AppCategory.PLAY_STORE,
        isFavorite = false,
        isHidden = hidden,
        functionalCategory = AppFunctionalCategory.STREAMING_TV,
    )

    private fun cw(title: String) = WatchNextProgramItem(
        id = title,
        packageName = "com.example.tv",
        appLabel = "Serviço",
        title = title,
        episodeTitle = null,
        seasonNumber = null,
        episodeNumber = null,
        posterUri = null,
        intentUri = null,
        progressFraction = null,
        lastEngagementMillis = 0L,
        origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
    )

    @Test
    fun `pesquisa filtra apps e CW e ignora ocultas e consulta vazia`() {
        val apps = listOf(app("Stremio", "com.stremio.one"), app("SmartTube", "org.smarttube"), app("Segredo", "com.segredo", hidden = true))
        assertEquals(1, GlobalSearchEngine.searchApps("str", apps).size) // Stremio; SmartTube nao contem "str"
        assertEquals(0, GlobalSearchEngine.searchApps("", apps).size)
        assertEquals(0, GlobalSearchEngine.searchApps("segredo", apps).size)
        val items = listOf(cw("Stranger Things"), cw("Dark"))
        assertEquals(1, GlobalSearchEngine.searchContinueWatching("stranger", items).size)
    }

    @Test
    fun `atalhos de definicoes respeitam o flavor`() {
        val visible = GlobalSearchEngine.visibleSettingsShortcuts().map { it.section }
        if (BuildConfig.ENABLE_COMPANION_BRIDGE) {
            assertTrue(SettingsSection.PUREG_DEBLOAT in visible)
        } else {
            assertFalse(SettingsSection.PUREG_DEBLOAT in visible)
        }
        if (BuildConfig.ENABLE_DEV_LAB) {
            assertTrue(SettingsSection.DEV_LAB in visible)
        } else {
            assertFalse(SettingsSection.DEV_LAB in visible)
        }
        assertFalse(SettingsSection.ABOUT_UPDATES in visible)
    }

    @Test
    fun `normalize remove acentos e pesquisa por titulo localizado`() {
        assertEquals("aparencia", GlobalSearchEngine.normalize("Aparência"))
        assertEquals("ecra", GlobalSearchEngine.normalize("Ecrã"))
        // Titulo localizado revolucionado no idioma ativo (ex.: EN Appearance) casa mesmo sem sinonimo PT.
        val hits = GlobalSearchEngine.searchSettings("appear", { section ->
            if (section == SettingsSection.APPEARANCE) "Appearance" else "Other"
        }, { "Theme and menus" })
        assertEquals(1, hits.size)
        assertEquals(SettingsSection.APPEARANCE, hits.first().section)
    }

    @Test
    fun `dialog de voz usa ic_mic vetorial`() {
        val f = listOf(
            File("app/src/main/java/io/pureg/launcher/ui/components/GlobalSearchDialog.kt"),
            File("src/main/java/io/pureg/launcher/ui/components/GlobalSearchDialog.kt"),
        ).first { it.isFile }
        assertTrue(f.readText().contains("R.drawable.ic_mic"))
        val mic = listOf(
            File("app/src/main/res/drawable/ic_mic.xml"),
            File("src/main/res/drawable/ic_mic.xml"),
        ).first { it.isFile }
        assertTrue(mic.readText().contains("<vector"))
    }

    @Test
    fun `politica de widgets normaliza move e persiste por codificacao`() {
        val normalized = WidgetLayoutPolicy.normalize(
            storedOrder = listOf("RAM", "DESCONHECIDO", "CLOCK"),
            storedDisabled = setOf("weather"),
            storedSizes = mapOf("RAM" to "WIDE"),
        )
        assertEquals(BuiltinWidgetId.entries.size, normalized.size)
        assertEquals(BuiltinWidgetId.RAM, normalized.first().id)
        assertEquals(WidgetSize.WIDE, normalized.first().size)
        assertFalse(normalized.first { it.id == BuiltinWidgetId.WEATHER }.enabled)

        val moved = WidgetLayoutPolicy.move(normalized, 0, 2)
        assertEquals(BuiltinWidgetId.RAM, moved[2].id)

        val roundTrip = WidgetLayoutPolicy.normalize(
            storedOrder = WidgetLayoutPolicy.encodeOrder(moved),
            storedDisabled = WidgetLayoutPolicy.encodeDisabled(moved),
            storedSizes = WidgetLayoutPolicy.encodeSizes(moved),
        )
        assertEquals(moved, roundTrip)
    }

    @Test
    fun `manifesto sem RECORD_AUDIO e busca usa intent padrao`() {
        val candidates = listOf(
            File("app/src/main/AndroidManifest.xml"),
            File("src/main/AndroidManifest.xml"),
        )
        val manifest = candidates.first { it.isFile }.readText()
        assertFalse(manifest.contains("RECORD_AUDIO"))
        val search = File("app/src/main/java/io/pureg/launcher/ui/components/GlobalSearchDialog.kt")
        val searchFile = listOf(
            File("app/src/main/java/io/pureg/launcher/ui/components/GlobalSearchDialog.kt"),
            File("src/main/java/io/pureg/launcher/ui/components/GlobalSearchDialog.kt"),
        ).first { it.isFile }
        assertTrue(searchFile.readText().contains("RecognizerIntent.ACTION_RECOGNIZE_SPEECH"))
        assertTrue(searchFile.readText().contains("ActivityNotFoundException"))
    }
}
