package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.feature.apps.AppsSortOrder
import io.pureg.launcher.feature.apps.RawInstalledApp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.ui.AppsCatalogLogic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class Fase1DesignSystemAndPerfTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("app/$relativePath"))
        return candidates.first { it.exists() }
    }

    private fun luminance(color: Color): Double {
        fun linear(c: Float): Double {
            val d = c.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }

    private fun contrast(fg: Color, bg: Color): Double {
        val resolvedBg = if (bg.alpha < 1f) bg.compositeOver(Color(0xFF090C11)) else bg
        val resolvedFg = if (fg.alpha < 1f) fg.compositeOver(resolvedBg) else fg
        val l1 = luminance(resolvedFg)
        val l2 = luminance(resolvedBg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun `todos os 9 perfis em Dia e Noite garantem fisica de foco unica, raios coerentes e contraste WCAG AA`() {
        val dayPeriods = listOf(DayPeriod.DAY, DayPeriod.NIGHT)
        for (profile in PureGDesignProfile.entries) {
            for (period in dayPeriods) {
                val scheme = resolveVisualScheme(profile = profile, dayPeriod = period)

                // Física de foco única e Quiet Until Focused
                assertEquals(1.04f, scheme.focusScale, 0.0001f)
                assertEquals(1.02f, scheme.focusScaleLine, 0.0001f)
                assertEquals(2.5.dp, scheme.focusBorderWidth)
                assertEquals(140, scheme.focusAnimationDurationMs)
                assertEquals(Color.Transparent, scheme.itemNormalBorder)

                // Raios coerentes por família
                when {
                    profile.isNothing -> {
                        assertEquals(8.dp, scheme.chipRadius)
                        assertEquals(12.dp, scheme.cardRadius)
                    }
                    profile.isGlass -> {
                        assertEquals(999.dp, scheme.chipRadius)
                        assertEquals(22.dp, scheme.cardRadius)
                    }
                    else -> {
                        assertEquals(12.dp, scheme.chipRadius)
                        assertEquals(16.dp, scheme.cardRadius)
                    }
                }

                // Contraste WCAG AA em texto principal, secundário, foco e outline Material Day
                val textOnCard = contrast(scheme.onSurface, scheme.cardSurface)
                assertTrue(
                    "$profile/$period onSurface vs cardSurface=$textOnCard",
                    textOnCard >= 4.5,
                )
                val focusedContrast = contrast(scheme.itemFocusedText, scheme.itemFocusedBg)
                assertTrue(
                    "$profile/$period focused contrast=$focusedContrast",
                    focusedContrast >= 4.5,
                )
            }
        }

        val matDay = resolveVisualScheme(PureGDesignProfile.MATERIAL_TONAL, DayPeriod.DAY)
        val outlineRatio = contrast(matDay.outline, matDay.surface)
        assertTrue(
            "MATERIAL_TONAL Dia outline deve atingir >= 4.5:1 (obtido $outlineRatio)",
            outlineRatio >= 4.5,
        )
    }

    @Test
    fun `escala tipografica efetiva garante piso 14sp para corpo nos tres temas`() {
        assertTrue(PureGTypography.bodyMedium.fontSize >= 14.sp)
        assertTrue(GlassTypography.bodyMedium.fontSize >= 14.sp)
        assertTrue(NothingOsTypography.bodyMedium.fontSize >= 14.sp)
        assertTrue(NothingOsTypography.labelLarge.fontSize >= 14.sp)
    }

    @Test
    fun `prismaGlassBrush e prismaNavBrush reutilizam singletons sem alocacao por recomposicao`() {
        assertSame(prismaGlassBrush(isDay = true), prismaGlassBrush(isDay = true))
        assertSame(prismaGlassBrush(isDay = false), prismaGlassBrush(isDay = false))
        assertSame(prismaNavBrush(isDay = true), prismaNavBrush(isDay = true))
        assertSame(prismaNavBrush(isDay = false), prismaNavBrush(isDay = false))
    }

    @Test
    fun `estado global mutavel PureGTokens e PureGColors foram removidos da base Compose`() {
        val colorKt = appFile("src/main/java/io/pureg/launcher/ui/theme/Color.kt").readText()
        assertFalse("Color.kt não pode conter mutableStateOf", colorKt.contains("mutableStateOf"))
        assertFalse("Color.kt não pode conter PureGColors", colorKt.contains("object PureGColors"))

        val themeKt = appFile("src/main/java/io/pureg/launcher/ui/theme/Theme.kt").readText()
        assertFalse("Theme.kt não pode conter SideEffect mutando globals", themeKt.contains("SideEffect"))
        assertFalse("Theme.kt não pode ler/escrever PureGTokens.active*", themeKt.contains("PureGTokens.active"))

        val cardsKt = appFile("src/main/java/io/pureg/launcher/ui/components/PureGCards.kt").readText()
        assertFalse(
            "PureGToggleRowCard não deve ter pílula redundante Ativo/Desativado ao lado do switch",
            cardsKt.contains("R.string.common_active") || cardsKt.contains("R.string.common_inactive"),
        )

        val focusDefaultsKt = appFile("src/main/java/io/pureg/launcher/ui/theme/TvFocusDefaults.kt").readText()
        assertFalse(focusDefaultsKt.contains("PureGTokens"))
        assertFalse(focusDefaultsKt.contains("PureGColors"))
        assertTrue(focusDefaultsKt.contains("LocalPureGVisualScheme.current"))

        val mainActKt = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()
        val scrimResolves = Regex("WallpaperScrimProgression\\.resolve\\(").findAll(mainActKt).count()
        assertEquals("MainActivity deve calcular WallpaperScrimProgression apenas 1 vez", 1, scrimResolves)
        assertTrue(mainActKt.contains("extraScrimAlphaProvider ="))

        // Zero referências a PureGColors em todos os source sets produtivos
        listOf("src/main", "src/github", "src/playStore").forEach { sourceDir ->
            appFile(sourceDir).walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .forEach { file ->
                    val content = file.readText()
                    assertFalse(
                        "${file.path} ainda referencia PureGColors",
                        content.contains("PureGColors"),
                    )
                }
        }
    }

    @Test
    fun `fatiamento PERF-01 nao recomputa catalogo de apps ao avancar relogio 1 minuto nem ao mudar tema`() = runTest {
        val rawAppsFlow = MutableStateFlow(
            listOf(
                RawInstalledApp(
                    packageName = "com.example.b",
                    activityName = ".Main",
                    label = "Bravo",
                    installerPackageName = "com.android.vending",
                    hasLeanbackLauncher = true,
                    hasTvBanner = true,
                    isSystemApp = false,
                ),
                RawInstalledApp(
                    packageName = "com.example.a",
                    activityName = ".Main",
                    label = "Alfa",
                    installerPackageName = "com.android.vending",
                    hasLeanbackLauncher = true,
                    hasTvBanner = true,
                    isSystemApp = false,
                ),
            ),
        )
        val prefsFlow = MutableStateFlow(
            LauncherPreferences(
                favoritePackages = listOf("com.example.a"),
                appsSortOrder = AppsSortOrder.ALPHABETICAL,
            ),
        )
        // 12:00:00 UTC exato — janela [12:00, 12:10)
        val baseTickMs = 1_700_006_400_000L
        val clockTickFlow = MutableStateFlow(baseTickMs)

        var recomputeCount = 0
        val appsCatalogFlow = combine(
            rawAppsFlow,
            prefsFlow.map { AppsCatalogLogic.policyKeyFrom(it) }.distinctUntilChanged(),
        ) { rawApps, policy ->
            recomputeCount++
            AppsCatalogLogic.buildCatalogSnapshot(rawApps = rawApps, policy = policy)
        }

        val orbitBucketFlow = clockTickFlow
            .map { AppsCatalogLogic.quantizeOrbitBucketMillis(it) }
            .distinctUntilChanged()

        val emissions = mutableListOf<Pair<Int, Long>>()
        val collectorJob = launch {
            combine(appsCatalogFlow, orbitBucketFlow) { catalog, bucket ->
                catalog.allVisibleApps.size to bucket
            }.collect { emissions += it }
        }

        testScheduler.advanceUntilIdle()
        assertEquals(1, recomputeCount)
        assertEquals(1, emissions.size)

        // Avança o relógio 1 minuto (60s) 3 vezes dentro da mesma janela de 10 minutos
        clockTickFlow.value = baseTickMs + 60_000L
        testScheduler.advanceUntilIdle()
        clockTickFlow.value = baseTickMs + 120_000L
        testScheduler.advanceUntilIdle()
        clockTickFlow.value = baseTickMs + 180_000L
        testScheduler.advanceUntilIdle()

        assertEquals(
            "Avançar o relógio minuto a minuto não deve reordenar o catálogo de apps",
            1,
            recomputeCount,
        )
        assertEquals(
            "Orbit bucket mantém-se estável nos mesmos 10 minutos sem emitir UI inteira",
            1,
            emissions.size,
        )

        // Muda tema (fora de AppsPolicyKey) -> 0 recomputações do catálogo de apps
        prefsFlow.value = prefsFlow.value.copy(menuThemeMode = MenuThemeMode.LIQUID_GLASS)
        testScheduler.advanceUntilIdle()
        assertEquals(1, recomputeCount)

        // Avança para o próximo bucket de 10 minutos -> orbit emite, mas appsCatalog NÃO recompõe
        clockTickFlow.value = baseTickMs + AppsCatalogLogic.ORBIT_BUCKET_MILLIS
        testScheduler.advanceUntilIdle()
        assertEquals(2, emissions.size)
        assertEquals(1, recomputeCount)

        // Muda favoritos -> agora sim o catálogo recalcula uma única vez
        prefsFlow.value = prefsFlow.value.copy(favoritePackages = listOf("com.example.a", "com.example.b"))
        testScheduler.advanceUntilIdle()
        assertEquals(2, recomputeCount)

        collectorJob.cancel()
    }
}
