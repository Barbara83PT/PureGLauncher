package io.pureg.launcher.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Arquitetura modular de 5 categorias unificadas das Definições PureG Pro:
 * ordem, ausência de duplicados e migração segura das secções legadas.
 */
class SettingsSectionLayoutTest {

    @Test
    fun `painel principal tem cinco categorias unicas em qualquer flavor`() {
        val githubOrder = SettingsSection.visibleOrder(includeDebloat = true, includeDevLab = true)
        val playStoreOrder = SettingsSection.visibleOrder(includeDebloat = false, includeDevLab = false)

        assertEquals(githubOrder.size, githubOrder.distinct().size)
        assertEquals(5, githubOrder.size)
        assertEquals(githubOrder, playStoreOrder)
    }

    @Test
    fun `ordem das 5 categorias corresponde a especificacao PureG Pro`() {
        assertEquals(
            listOf(
                SettingsSection.APPEARANCE,
                SettingsSection.BACKGROUND_LOCK,
                SettingsSection.WATCH_NEXT,
                SettingsSection.GENERAL_SYSTEM,
                SettingsSection.ADVANCED_ABOUT,
            ),
            SettingsSection.visibleOrder(),
        )
    }

    @Test
    fun `sobre e secções isoladas legadas foram consolidadas em Geral e Avancado`() {
        val names = SettingsSection.entries.map { it.name }
        assertFalse("ABOUT_UPDATES nao pode existir no enum", "ABOUT_UPDATES" in names)
        assertFalse("PUREG_DEBLOAT vive dentro de ADVANCED_ABOUT", "PUREG_DEBLOAT" in names)
        assertFalse("DEV_LAB vive dentro de ADVANCED_ABOUT", "DEV_LAB" in names)
        assertTrue(SettingsSection.GENERAL_SYSTEM in SettingsSection.entries)
        assertTrue(SettingsSection.ADVANCED_ABOUT in SettingsSection.entries)
    }

    @Test
    fun `wallpaper e ecra de bloqueio permanecem unificados em BACKGROUND_LOCK`() {
        val order = SettingsSection.visibleOrder()
        assertFalse("DynamicWallpaper não é mais uma secção" in order.map { it.name })
        assertEquals(1, order.count { it == SettingsSection.BACKGROUND_LOCK })
    }

    @Test
    fun `migracao mapeia todas as seccoes antigas para os 5 paineis`() {
        assertEquals(SettingsSection.BACKGROUND_LOCK, SettingsSection.migrateLegacySection("DYNAMIC_WALLPAPER"))
        assertEquals(SettingsSection.BACKGROUND_LOCK, SettingsSection.migrateLegacySection("SCREENSAVER"))
        assertEquals(SettingsSection.GENERAL_SYSTEM, SettingsSection.migrateLegacySection("SYSTEM"))
        assertEquals(SettingsSection.GENERAL_SYSTEM, SettingsSection.migrateLegacySection("SYSTEM_PERFORMANCE"))
        assertEquals(SettingsSection.ADVANCED_ABOUT, SettingsSection.migrateLegacySection("CLEANYOURTV"))
        assertEquals(SettingsSection.ADVANCED_ABOUT, SettingsSection.migrateLegacySection("PUREG_DEBLOAT"))
        assertEquals(SettingsSection.ADVANCED_ABOUT, SettingsSection.migrateLegacySection("DEV_LAB"))
        assertEquals(SettingsSection.ADVANCED_ABOUT, SettingsSection.migrateLegacySection("ABOUT"))
        assertEquals(SettingsSection.APPEARANCE, SettingsSection.migrateLegacySection("appearance"))
        assertNotEquals(null, SettingsSection.migrateLegacySection("WATCH_NEXT"))
        assertEquals(null, SettingsSection.migrateLegacySection("SECCAO_INEXISTENTE"))
        assertEquals(null, SettingsSection.migrateLegacySection(null))
    }
}
