package io.pureg.launcher.ui.components

import io.pureg.launcher.ui.theme.PureGDesignProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LockScreenContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `ecra de bloqueio cobre os 9 perfis e desbloqueia exclusivamente com BACK no comando`() {
        val overlaySrc = appFile("src/main/java/io/pureg/launcher/ui/components/PureGScreensaverOverlay.kt").readText()
        for (profile in PureGDesignProfile.entries) {
            assertTrue(
                "PureGScreensaverOverlay tem de cobrir o perfil ${profile.name}",
                overlaySrc.contains("PureGDesignProfile.${profile.name}"),
            )
        }
        assertTrue(
            "PureGScreensaverOverlay tem de desbloquear apenas com KEYCODE_BACK",
            overlaySrc.contains("KeyEvent.KEYCODE_BACK"),
        )
        assertFalse(
            "PureGScreensaverOverlay não deve usar .clickable que dispara com DPAD OK",
            overlaySrc.contains(".clickable("),
        )

        val ptStrings = appFile("src/main/res/values-pt-rPT/strings.xml").readText()
        val enStrings = appFile("src/main/res/values/strings.xml").readText()
        assertTrue(ptStrings.contains("<string name=\"screensaver_exit_hint\">Premir Voltar para desbloquear</string>"))
        assertTrue(enStrings.contains("<string name=\"screensaver_exit_hint\">Press Back to unlock</string>"))
        assertTrue(ptStrings.contains("<string name=\"screensaver_back_badge\">[VOLTAR] DESBLOQUEAR</string>"))
    }
}
