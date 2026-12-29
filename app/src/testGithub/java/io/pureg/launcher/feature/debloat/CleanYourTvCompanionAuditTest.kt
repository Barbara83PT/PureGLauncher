package io.pureg.launcher.feature.debloat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CleanYourTvCompanionAuditTest {

    private fun repoFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("app/$relativePath"))
        return candidates.first { it.exists() }
    }

    @Test
    fun `D-01 restoreStockLauncher usa timeout de pelo menos 30s e UI so abre picker apos sucesso`() {
        assertTrue(CleanYourTvCompanionClient.BRIDGE_RESTORE_STOCK_TIMEOUT_MS >= 30_000L)
        assertTrue(CleanYourTvCompanionClient.BRIDGE_LONG_OPERATION_TIMEOUT_MS >= 30_000L)
        assertTrue(CleanYourTvCompanionClient.BRIDGE_INTERACTIVE_TIMEOUT_MS >= 15_000L)

        val client = repoFile("src/github/java/io/pureg/launcher/feature/debloat/CleanYourTvCompanionClient.kt").readText()
        val restoreBlock = client.substringAfter("suspend fun restoreStockLauncher")
            .substringBefore("suspend fun syncAppearance")
        assertTrue(restoreBlock.contains("timeoutMs = BRIDGE_RESTORE_STOCK_TIMEOUT_MS"))
        assertTrue(restoreBlock.contains("bridge.restoreStockLauncher"))

        val ui = repoFile("src/github/java/io/pureg/launcher/feature/debloat/CleanYourTvCompanionUi.kt").readText()
        assertTrue(ui.contains("val restored = client.restoreStockLauncher(reenableDisabledPackages = true)"))
        assertTrue(ui.contains("if (restored)"))
        val restoreUiBlock = ui.substringAfter("val restored = client.restoreStockLauncher")
            .substringBefore("modifier = Modifier.focusRequester(firstActionRequester)")
        assertTrue(restoreUiBlock.indexOf("close()") < restoreUiBlock.indexOf("onFallbackToSystemPicker()"))
        assertTrue(restoreUiBlock.contains("Toast.makeText"))
    }

    @Test
    fun `D-02 e E-03 cliente distingue timeout e usa ligacao persistente sem rebind por chamada`() {
        val client = repoFile("src/github/java/io/pureg/launcher/feature/debloat/CleanYourTvCompanionClient.kt").readText()
        assertTrue(client.contains("ensureBridge(component)"))
        assertTrue(client.contains("persistentBridge"))
        assertTrue(client.contains("persistentConnection"))
        assertTrue(client.contains("timeoutMs = BRIDGE_LONG_OPERATION_TIMEOUT_MS"))
        assertTrue(client.contains("adbStatus = WatchNextAdbCooldownPolicy.STATUS_TIMEOUT"))

        val invokeBlock = client.substringAfter("private suspend fun <T> invokeBridge")
            .substringBefore("private fun closeConnection")
        assertTrue(invokeBlock.contains("val bridge = ensureBridge(component)"))
        assertTrue(invokeBlock.contains("callDeferred.await()"))
        assertTrue(!invokeBlock.contains("unbindService"))

        val repository = repoFile("src/main/java/io/pureg/launcher/feature/watchnext/WatchNextRepository.kt").readText()
        assertTrue(repository.contains("WatchNextAdbCooldownPolicy.shouldStartCooldown"))
        assertTrue(repository.contains("WatchNextAdbCooldownPolicy.shouldClearCooldown"))
    }

    @Test
    fun `E-01 normaliza perfil e dia noite para valores aceites pela ponte`() {
        assertEquals("GOOGLE_TV", CleanYourTvBridgeContract.normalizeProfileName("MATERIAL_TONAL"))
        assertEquals("GOOGLE_TV", CleanYourTvBridgeContract.normalizeProfileName("GOOGLE_TV"))
        assertEquals("GOOGLE_TV", CleanYourTvBridgeContract.normalizeProfileName(" material "))
        assertEquals("LIQUID_GLASS", CleanYourTvBridgeContract.normalizeProfileName("GLASS_CRISTAL"))
        assertEquals("LIQUID_GLASS", CleanYourTvBridgeContract.normalizeProfileName("LIQUID_GLASS"))
        assertEquals("NOTHING_OS", CleanYourTvBridgeContract.normalizeProfileName("NOTHING_DOT"))
        assertEquals("NOTHING_OS", CleanYourTvBridgeContract.normalizeProfileName("NOTHING_OS"))
        assertNull(CleanYourTvBridgeContract.normalizeProfileName("GOOGLE_TV_DAY"))
        assertNull(CleanYourTvBridgeContract.normalizeProfileName(""))

        assertEquals("AUTO", CleanYourTvBridgeContract.normalizeDayNightMode("AUTO"))
        assertEquals("AUTO", CleanYourTvBridgeContract.normalizeDayNightMode("SYSTEM"))
        assertEquals("DAY", CleanYourTvBridgeContract.normalizeDayNightMode("day"))
        assertEquals("DAY", CleanYourTvBridgeContract.normalizeDayNightMode("LIGHT"))
        assertEquals("NIGHT", CleanYourTvBridgeContract.normalizeDayNightMode("dark"))
        assertNull(CleanYourTvBridgeContract.normalizeDayNightMode("GOOGLE_TV"))
        assertNull(CleanYourTvBridgeContract.normalizeDayNightMode("LIQUID_GLASS"))
        assertNull(CleanYourTvBridgeContract.normalizeDayNightMode(""))

        val client = repoFile("src/github/java/io/pureg/launcher/feature/debloat/CleanYourTvCompanionClient.kt").readText()
        assertTrue(client.contains("CleanYourTvBridgeContract.normalizeProfileName"))
        assertTrue(client.contains("CleanYourTvBridgeContract.normalizeDayNightMode"))

        val settings = repoFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        val main = repoFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()
        assertTrue(settings.contains("themeModeName = uiState.glassDayNightMode.storedValue"))
        assertTrue(!settings.contains("themeModeName = uiState.menuThemeMode.name"))
        assertTrue(main.contains("themeModeName = uiState.glassDayNightMode.storedValue"))
        assertTrue(!main.contains("themeModeName = uiState.menuThemeMode.name"))
    }
}
