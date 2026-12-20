package io.pureg.launcher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Testes unitários para navegação D-Pad RTL ([CRIT-04]) e contratos de desempenho
 * de [ExpressiveTileEffects] ([CRIT-05]) e [DynamicWallpaperLayer] ([CRIT-06]).
 */
class DpadRtlFocusResolverTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `mapeamento horizontal mantem LTR intacto e espelha start e end em RTL`() {
        val ltr = DpadRtlFocusResolver.resolveHorizontal(
            isRtl = false,
            start = "START_TARGET",
            end = "END_TARGET",
        )
        assertEquals("START_TARGET", ltr.left)
        assertEquals("END_TARGET", ltr.right)

        val rtl = DpadRtlFocusResolver.resolveHorizontal(
            isRtl = true,
            start = "START_TARGET",
            end = "END_TARGET",
        )
        assertEquals("END_TARGET", rtl.left)
        assertEquals("START_TARGET", rtl.right)
    }

    @Test
    fun `limites parciais nao sobrescrevem direcao oposta em LTR nem em RTL`() {
        val rtlStartOnly = DpadRtlFocusResolver.resolveHorizontal(
            isRtl = true,
            start = "CANCEL",
            end = null,
        )
        assertNull(rtlStartOnly.left)
        assertEquals("CANCEL", rtlStartOnly.right)

        val rtlEndOnly = DpadRtlFocusResolver.resolveHorizontal(
            isRtl = true,
            start = null,
            end = "NEXT",
        )
        assertEquals("NEXT", rtlEndOnly.left)
        assertNull(rtlEndOnly.right)
    }

    @Test
    fun `ExpressiveTileEffects usa cache em DrawModifierNode e DynamicWallpaperLayer respeita RGB_565`() {
        val expressive = appFile("src/main/java/io/pureg/launcher/ui/components/ExpressiveTileEffects.kt").readText()
        assertTrue(expressive.contains("DrawModifierNode"))
        assertTrue(expressive.contains("buildCachedGeometry"))
        assertFalse(expressive.contains("this.drawWithContent"))

        val dynamicWall = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/DynamicWallpaperLayer.kt").readText()
        assertTrue(dynamicWall.contains("Bitmap.createBitmap(w, h, outputConfig)"))
        assertTrue(dynamicWall.contains("baseBmp.recycle()"))
        assertTrue(dynamicWall.contains("preferredConfig = outputConfig"))
    }
}
