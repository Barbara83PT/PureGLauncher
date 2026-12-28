package io.pureg.launcher.feature.watchnext

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WatchNextDeepLinkSanitizerTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("app/$relativePath"))
        return candidates.first { it.exists() }
    }

    @Test
    fun `classifyDeepLinkScheme distingue intent, android-app e URI generico`() {
        assertNull(WatchNextRepository.classifyDeepLinkScheme("   "))
        assertEquals(
            WatchNextRepository.DeepLinkScheme.INTENT_URI,
            WatchNextRepository.classifyDeepLinkScheme("intent://watch/123#Intent;scheme=https;end"),
        )
        assertEquals(
            WatchNextRepository.DeepLinkScheme.ANDROID_APP_URI,
            WatchNextRepository.classifyDeepLinkScheme("android-app://com.netflix.ninja/https/netflix.com/watch/1"),
        )
        assertEquals(
            WatchNextRepository.DeepLinkScheme.VIEW_URI,
            WatchNextRepository.classifyDeepLinkScheme("https://www.youtube.com/watch?v=abc"),
        )
    }

    @Test
    fun `isSafeDeepLinkTarget bloqueia componentes internos da launcher e pacotes nao esperados`() {
        val own = "io.pureg.launcher"

        // Tentativa maliciosa de redirecionar para componente interno da própria launcher
        assertFalse(
            WatchNextRepository.isSafeDeepLinkTarget(
                componentPackage = own,
                targetPackage = null,
                expectedPackage = "com.netflix.ninja",
                ownPackageName = own,
            ),
        )
        assertFalse(
            WatchNextRepository.isSafeDeepLinkTarget(
                componentPackage = own,
                targetPackage = null,
                expectedPackage = "",
                ownPackageName = own,
            ),
        )
        assertFalse(
            WatchNextRepository.isSafeDeepLinkTarget(
                componentPackage = null,
                targetPackage = own,
                expectedPackage = "",
                ownPackageName = own,
            ),
        )

        // Tentativa de redirecionar para outro pacote diferente do esperado
        assertFalse(
            WatchNextRepository.isSafeDeepLinkTarget(
                componentPackage = "com.malicious.app",
                targetPackage = null,
                expectedPackage = "com.netflix.ninja",
                ownPackageName = own,
            ),
        )
        assertFalse(
            WatchNextRepository.isSafeDeepLinkTarget(
                componentPackage = null,
                targetPackage = "com.malicious.app",
                expectedPackage = "com.netflix.ninja",
                ownPackageName = own,
            ),
        )

        // Alvos legítimos
        assertTrue(
            WatchNextRepository.isSafeDeepLinkTarget(
                componentPackage = "com.netflix.ninja",
                targetPackage = "com.netflix.ninja",
                expectedPackage = "com.netflix.ninja",
                ownPackageName = own,
            ),
        )
        assertTrue(
            WatchNextRepository.isSafeDeepLinkTarget(
                componentPackage = null,
                targetPackage = null,
                expectedPackage = "com.netflix.ninja",
                ownPackageName = own,
            ),
        )
    }

    @Test
    fun `sanitizeDeepLinkTarget remove flags URI_GRANT e suporta android-app seguro`() {
        val dangerousFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION

        val allowed = WatchNextRepository.sanitizeDeepLinkTarget(
            rawUri = "android-app://com.netflix.ninja/https/netflix.com/watch/123",
            expectedPackage = "com.netflix.ninja",
            ownPackageName = "io.pureg.launcher",
        ) { _, scheme ->
            WatchNextRepository.ParsedDeepLinkTarget(
                scheme = scheme,
                componentPackage = null,
                targetPackage = "com.netflix.ninja",
                flags = dangerousFlags,
            )
        }
        assertNotNull(allowed)
        assertEquals(WatchNextRepository.DeepLinkScheme.ANDROID_APP_URI, allowed?.scheme)
        assertEquals(0, (allowed?.flags ?: 0) and WatchNextRepository.URI_GRANT_FLAGS_MASK)
        assertTrue(((allowed?.flags ?: 0) and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)

        val blockedSelf = WatchNextRepository.sanitizeDeepLinkTarget(
            rawUri = "intent://pwn#Intent;component=io.pureg.launcher/.MainActivity;end",
            expectedPackage = "",
            ownPackageName = "io.pureg.launcher",
        ) { _, scheme ->
            WatchNextRepository.ParsedDeepLinkTarget(
                scheme = scheme,
                componentPackage = "io.pureg.launcher",
                targetPackage = "io.pureg.launcher",
                flags = dangerousFlags,
            )
        }
        assertNull(blockedSelf)
    }

    @Test
    fun `LauncherViewModel openContinueWatchingItem delega sanitizacao unica em WatchNextRepository`() {
        val vmSrc = appFile("src/main/java/io/pureg/launcher/ui/LauncherViewModel.kt").readText()
        val openFn = vmSrc
            .substringAfter("fun openContinueWatchingItem(")
            .substringBefore("fun setDreamShowClock(")

        assertTrue(openFn.contains("WatchNextRepository.buildSafeDeepLinkIntent("))
        assertFalse(openFn.contains("Intent.parseUri("))

        val repoSrc = appFile("src/main/java/io/pureg/launcher/feature/watchnext/WatchNextRepository.kt").readText()
        assertTrue(repoSrc.contains("Intent.URI_ANDROID_APP_SCHEME"))
        assertTrue(repoSrc.contains("selector = null"))
    }
}
