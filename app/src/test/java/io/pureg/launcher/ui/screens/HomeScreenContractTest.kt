package io.pureg.launcher.ui.screens

import io.pureg.launcher.ui.theme.PureGDesignProfile
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HomeScreenContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `HomeScreen mapeia os 9 perfis nas 3 arquiteturas oficiais do Stitch`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt").readText()
        for (profile in PureGDesignProfile.entries) {
            assertTrue(
                "HomeScreen tem de mapear o perfil ${profile.name}",
                src.contains("PureGDesignProfile.${profile.name}"),
            )
        }
        assertTrue(src.contains("HomeZenTopStrip"))
        assertTrue(src.contains("HomeExpressiveTopSection"))
        assertTrue(src.contains("HomeTrioTopSection"))
    }
}
