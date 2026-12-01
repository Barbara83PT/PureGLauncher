package io.pureg.launcher.feature.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSourceClassifierTest {

    @Test
    fun `apps ocultas vao sempre para HIDDEN independentemente da origem`() {
        val category = AppSourceClassifier.classify(
            isHidden = true,
            hasLeanbackLauncher = true,
            installerPackageName = "com.android.vending",
            isSystemApp = false,
        )

        assertEquals(AppCategory.HIDDEN, category)
    }

    @Test
    fun `apps sem manifesto Leanback vao para SIDELOAD_SMARTPHONE mesmo via loja`() {
        val category = AppSourceClassifier.classify(
            isHidden = false,
            hasLeanbackLauncher = false,
            installerPackageName = "com.android.vending",
            isSystemApp = false,
        )

        assertEquals(AppCategory.SIDELOAD_SMARTPHONE, category)
    }

    @Test
    fun `apps Leanback instaladas via Google Play ou de sistema pre-instaladas vao para PLAY_STORE`() {
        assertEquals(
            AppCategory.PLAY_STORE,
            AppSourceClassifier.classify(
                isHidden = false,
                hasLeanbackLauncher = true,
                installerPackageName = "com.android.vending",
                isSystemApp = false,
            ),
        )
        assertEquals(
            AppCategory.PLAY_STORE,
            AppSourceClassifier.classify(
                isHidden = false,
                hasLeanbackLauncher = true,
                installerPackageName = null,
                isSystemApp = true,
            ),
        )
    }

    @Test
    fun `apps Leanback de Aurora Store Aptoide TV Amazon ou F-Droid vao para OTHER_STORES`() {
        val installers = listOf(
            "com.aurora.store",
            "cm.aptoidetv.pt",
            "com.amazon.venezia",
            "org.fdroid.fdroid",
        )
        installers.forEach { installer ->
            assertEquals(
                AppCategory.OTHER_STORES,
                AppSourceClassifier.classify(
                    isHidden = false,
                    hasLeanbackLauncher = true,
                    installerPackageName = installer,
                    isSystemApp = false,
                ),
            )
        }
    }

    @Test
    fun `apk instalado manualmente com Leanback sem loja reconhecida vai para SIDELOAD_SMARTPHONE`() {
        assertEquals(
            AppCategory.SIDELOAD_SMARTPHONE,
            AppSourceClassifier.classify(
                isHidden = false,
                hasLeanbackLauncher = true,
                installerPackageName = "com.google.android.packageinstaller",
                isSystemApp = false,
            ),
        )
        assertEquals(
            AppCategory.SIDELOAD_SMARTPHONE,
            AppSourceClassifier.classify(
                isHidden = false,
                hasLeanbackLauncher = true,
                installerPackageName = null,
                isSystemApp = false,
            ),
        )
    }

    @Test
    fun `orderApps respeita ordem personalizada e ordena novas apps alfabeticamente`() {
        val apps = listOf(
            fakeApp("pkg.youtube", "YouTube"),
            fakeApp("pkg.disney", "Disney+"),
            fakeApp("pkg.netflix", "Netflix"),
            fakeApp("pkg.apple", "Apple TV"),
        )

        val ordered = AppSourceClassifier.orderApps(
            apps = apps,
            customOrder = listOf("pkg.youtube", "pkg.netflix"),
        )

        assertEquals(
            listOf("pkg.youtube", "pkg.netflix", "pkg.apple", "pkg.disney"),
            ordered.map { it.packageName },
        )
    }

    @Test
    fun `movePackageInOrder move elemento respeitando limites e preserva pacotes de outras categorias`() {
        val visible = listOf("pkg.a", "pkg.b", "pkg.c", "pkg.d", "pkg.e")
        val existingFull = listOf("other.1", "pkg.a", "pkg.b", "other.2", "pkg.c", "pkg.d", "pkg.e")

        // Mover pkg.b uma posição para a esquerda (-1)
        val movedLeft = AppSourceClassifier.movePackageInOrder(
            currentVisibleOrder = visible,
            existingFullOrder = existingFull,
            packageName = "pkg.b",
            delta = -1,
        )
        assertEquals(
            listOf("other.1", "pkg.b", "pkg.a", "other.2", "pkg.c", "pkg.d", "pkg.e"),
            movedLeft,
        )

        // Mover pkg.a uma linha para baixo (+4) em grelha de 4 colunas
        val movedDown = AppSourceClassifier.movePackageInOrder(
            currentVisibleOrder = visible,
            existingFullOrder = existingFull,
            packageName = "pkg.a",
            delta = 4,
        )
        assertEquals(
            listOf("other.1", "pkg.b", "pkg.c", "other.2", "pkg.d", "pkg.e", "pkg.a"),
            movedDown,
        )

        // Limite inferior: tentar mover pkg.a além do início mantém a ordem
        val clampedStart = AppSourceClassifier.movePackageInOrder(
            currentVisibleOrder = visible,
            existingFullOrder = existingFull,
            packageName = "pkg.a",
            delta = -2,
        )
        assertEquals(existingFull, clampedStart)
    }

    private fun fakeApp(packageName: String, label: String): InstalledApp {
        return InstalledApp(
            packageName = packageName,
            activityName = "$packageName.MainActivity",
            label = label,
            installerPackageName = "com.android.vending",
            hasLeanbackLauncher = true,
            hasTvBanner = true,
            isSystemApp = false,
            category = AppCategory.PLAY_STORE,
            isFavorite = false,
            isHidden = false,
        )
    }
}
