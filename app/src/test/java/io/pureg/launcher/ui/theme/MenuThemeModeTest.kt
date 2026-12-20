package io.pureg.launcher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MenuThemeModeTest {

    @Test
    fun `entries contem exatamente os 3 temas exclusivos`() {
        assertEquals(
            listOf(MenuThemeMode.GOOGLE_TV, MenuThemeMode.LIQUID_GLASS, MenuThemeMode.NOTHING_OS),
            MenuThemeMode.entries,
        )
    }

    @Test
    fun `fromStored reconhece valores validos independentemente de maiusculas`() {
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored("GOOGLE_TV"))
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored("google_tv"))
        assertEquals(MenuThemeMode.LIQUID_GLASS, MenuThemeMode.fromStored("LIQUID_GLASS"))
        assertEquals(MenuThemeMode.LIQUID_GLASS, MenuThemeMode.fromStored("liquid_glass"))
        assertEquals(MenuThemeMode.NOTHING_OS, MenuThemeMode.fromStored("NOTHING_OS"))
        assertEquals(MenuThemeMode.NOTHING_OS, MenuThemeMode.fromStored("nothing_os"))
    }

    @Test
    fun `fromStored migra valores legados e desconhecidos para GOOGLE_TV`() {
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored("AUTO"))
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored("DAY"))
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored("NIGHT"))
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored(null))
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored(""))
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored("desconhecido"))
    }

    @Test
    fun `formas e tipografia distinguem os 3 temas exclusivos`() {
        assertNotEquals(shapesForTheme(MenuThemeMode.GOOGLE_TV), shapesForTheme(MenuThemeMode.LIQUID_GLASS))
        assertNotEquals(shapesForTheme(MenuThemeMode.GOOGLE_TV), shapesForTheme(MenuThemeMode.NOTHING_OS))
        assertNotEquals(shapesForTheme(MenuThemeMode.LIQUID_GLASS), shapesForTheme(MenuThemeMode.NOTHING_OS))

        assertNotEquals(typographyForTheme(MenuThemeMode.GOOGLE_TV), typographyForTheme(MenuThemeMode.NOTHING_OS))
        assertNotEquals(typographyForTheme(MenuThemeMode.GOOGLE_TV), typographyForTheme(MenuThemeMode.LIQUID_GLASS))
        assertNotEquals(typographyForTheme(MenuThemeMode.LIQUID_GLASS), typographyForTheme(MenuThemeMode.NOTHING_OS))

        assertNotEquals(chipShapeForTheme(MenuThemeMode.GOOGLE_TV), chipShapeForTheme(MenuThemeMode.NOTHING_OS))
        assertNotEquals(topBarCapsuleShapeForTheme(MenuThemeMode.LIQUID_GLASS), topBarCapsuleShapeForTheme(MenuThemeMode.NOTHING_OS))
        assertNotEquals(iconBadgeShapeForTheme(MenuThemeMode.GOOGLE_TV), iconBadgeShapeForTheme(MenuThemeMode.NOTHING_OS))
    }
}
