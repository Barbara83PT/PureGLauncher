package io.pureg.launcher.ui.screens

import io.pureg.launcher.ui.theme.PureGDesignProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WatchNextScreenContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `WatchNextScreen implementa todos os 9 perfis Stitch v2 e preserva regras D-Pad e titulos`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/screens/WatchNextScreen.kt").readText()
        for (profile in PureGDesignProfile.entries) {
            assertTrue(
                "WatchNextScreen tem de mapear o perfil ${profile.name}",
                src.contains("PureGDesignProfile.${profile.name}"),
            )
        }
        assertTrue(src.contains("ContinueWatchingHeroBackdrop("))
        assertTrue(src.contains("ContinueWatchingHeroInfoBlock("))
        assertTrue(src.contains("ContinueWatchingHeroLogic.shouldShowHeroBackdrop("))
        assertTrue(src.contains("WatchNextPanoramicCard"))
        assertTrue(src.contains("WatchNextNothingDotCard"))
        assertTrue(src.contains("WatchNextNothingMonoCard"))
        assertTrue(src.contains("WatchNextGlyphQueueCard"))
        assertTrue(src.contains("GlyphCircularProgressRing"))
        assertTrue(src.contains("scheme.focusBorderWidth"))
        assertTrue(src.contains("scheme.selectedBorderWidth"))
        assertTrue(src.contains("scheme.focusScale"))
        assertFalse(
            "WatchNextScreen não deve usar LazyRow para filas estreitas após Regra 8",
            src.contains("LazyRow("),
        )
    }
}
