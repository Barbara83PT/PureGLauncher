package io.pureg.launcher.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reorganização das Definições: ordem do painel, zero duplicados e migração das
 * secções antigas (para não perder preferências nem deep-links).
 */
class SettingsSectionLayoutTest {

    @Test
    fun `painel principal tem seis seccoes unicas no GitHub (sem duplicados)`() {
        val order = SettingsSection.visibleOrder(includeDebloat = true, includeDevLab = true)
        assertEquals(order.size, order.distinct().size)
        assertEquals(6, order.size)
    }

    @Test
    fun `ordem do painel corresponde ao desenho`() {
        assertEquals(
            listOf(
                SettingsSection.APPEARANCE,
                SettingsSection.BACKGROUND_LOCK,
                SettingsSection.WATCH_NEXT,
                SettingsSection.PUREG_DEBLOAT,
                SettingsSection.SYSTEM_PERFORMANCE,
                SettingsSection.DEV_LAB,
            ),
            SettingsSection.visibleOrder(includeDebloat = true, includeDevLab = true),
        )
    }

    @Test
    fun `sobre foi removido do enum de categorias da barra em qualquer flavor`() {
        val names = SettingsSection.entries.map { it.name }
        assertFalse("ABOUT_UPDATES nao pode existir no enum", "ABOUT_UPDATES" in names)
        listOf(false to false, false to true, true to false, true to true).forEach { (debloat, devLab) ->
            val order = SettingsSection.visibleOrder(includeDebloat = debloat, includeDevLab = devLab)
            assertTrue(order.all { it in SettingsSection.entries })
        }
    }

    @Test
    fun `playstore esconde debloat e dev lab mas mantem as restantes`() {
        val playStore = SettingsSection.visibleOrder(includeDebloat = false, includeDevLab = false)
        assertFalse(SettingsSection.PUREG_DEBLOAT in playStore)
        assertFalse(SettingsSection.DEV_LAB in playStore)
        assertTrue(SettingsSection.APPEARANCE in playStore)
        assertTrue(SettingsSection.BACKGROUND_LOCK in playStore)
        assertTrue(SettingsSection.WATCH_NEXT in playStore)
        assertTrue(SettingsSection.SYSTEM_PERFORMANCE in playStore)
        assertEquals(4, playStore.size)
    }

    @Test
    fun `wallpaper e ecra de bloqueio deixaram de ser seccoes separadas`() {
        // Antes: DYNAMIC_WALLPAPER e SCREENSAVER separados (duplicavam opções).
        val order = SettingsSection.visibleOrder(true, true)
        assertFalse("DynamicWallpaper não é mais uma secção" in order.map { it.name })
        assertEquals(1, order.count { it == SettingsSection.BACKGROUND_LOCK })
    }

    @Test
    fun `migracao mapeia todas as seccoes antigas`() {
        assertEquals(SettingsSection.BACKGROUND_LOCK, SettingsSection.migrateLegacySection("DYNAMIC_WALLPAPER"))
        assertEquals(SettingsSection.BACKGROUND_LOCK, SettingsSection.migrateLegacySection("SCREENSAVER"))
        assertEquals(SettingsSection.PUREG_DEBLOAT, SettingsSection.migrateLegacySection("CLEANYOURTV"))
        assertEquals(SettingsSection.SYSTEM_PERFORMANCE, SettingsSection.migrateLegacySection("SYSTEM"))
        assertEquals(null, SettingsSection.migrateLegacySection("ABOUT"))
        assertEquals(SettingsSection.APPEARANCE, SettingsSection.migrateLegacySection("appearance"))
        assertNotEquals(null, SettingsSection.migrateLegacySection("WATCH_NEXT"))
        assertEquals(null, SettingsSection.migrateLegacySection("SECCAO_INEXISTENTE"))
        assertEquals(null, SettingsSection.migrateLegacySection(null))
    }
}
