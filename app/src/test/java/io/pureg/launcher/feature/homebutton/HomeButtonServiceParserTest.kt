package io.pureg.launcher.feature.homebutton

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeButtonServiceParserTest {

    private val selfPkg = "io.pureg.launcher"
    private val fullService = "io.pureg.launcher/io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService"
    private val shortService = "io.pureg.launcher/.feature.homebutton.PureGHomeAccessibilityService"

    @Test
    fun `appendComponent preserva servicos existentes e evita duplicados`() {
        val existing = "com.example.mapper/.MapperService"
        val updated = HomeButtonServiceParser.appendComponent(existing, fullService, shortService)
        assertEquals("$existing:$fullService", updated)

        // Formato abreviado já presente não deve duplicar
        val withShort = "$existing:$shortService"
        val deduped = HomeButtonServiceParser.appendComponent(withShort, fullService, shortService)
        assertEquals(withShort, deduped)
    }

    @Test
    fun `removeComponent remove apenas o servico da PureG mantendo terceiros`() {
        val mixed = "com.example.mapper/.MapperService:$fullService:com.other/.Service"
        val afterRemove = HomeButtonServiceParser.removeComponent(mixed, fullService, shortService)
        assertEquals("com.example.mapper/.MapperService:com.other/.Service", afterRemove)

        val shortMixed = "com.example.mapper/.MapperService:$shortService"
        assertEquals(
            "com.example.mapper/.MapperService",
            HomeButtonServiceParser.removeComponent(shortMixed, fullService, shortService),
        )
    }

    @Test
    fun `containsComponent reconhece formatos longo e abreviado`() {
        assertFalse(HomeButtonServiceParser.containsComponent(null, fullService, shortService))
        assertTrue(HomeButtonServiceParser.containsComponent(fullService, fullService, shortService))
        assertTrue(HomeButtonServiceParser.containsComponent("a/b:$shortService", fullService, shortService))
    }

    @Test
    fun `enabled_accessibility_services aceita todas as grafias de ComponentName`() {
        // Android devolve formatos diferentes conforme a build: classe totalmente qualificada
        // ou classe relativa com ponto inicial. Ambos têm de resolver para o mesmo serviço.
        val pkg = "io.pureg.launcher"
        val full = "$pkg/io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService"
        val short = "$pkg/.feature.homebutton.PureGHomeAccessibilityService"
        val raw = "com.other.app/.OtherService:$full:$short"

        assertTrue(HomeButtonServiceParser.matchesComponent(full, full, short))
        assertTrue(HomeButtonServiceParser.matchesComponent(short, full, short))
        assertTrue(HomeButtonServiceParser.containsComponent(raw, full, short))
        assertTrue(HomeButtonServiceParser.containsComponent(short, full, short))
    }

    @Test
    fun `enabled_accessibility_services rejeita outros pacotes e classes`() {
        val pkg = "io.pureg.launcher"
        val full = "$pkg/io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService"
        val short = "$pkg/.feature.homebutton.PureGHomeAccessibilityService"

        assertFalse(HomeButtonServiceParser.matchesComponent("com.outra.app/.Service", full, short))
        assertFalse(
            HomeButtonServiceParser.matchesComponent(
                "$pkg/.feature.homebutton.OutroServico",
                full,
                short,
            ),
        )
        assertFalse(HomeButtonServiceParser.containsComponent("com.outra.app/.X", full, short))
    }

    @Test
    fun `isServiceEnabled exige master switch ligado`() {
        val pkg = "io.pureg.launcher"
        val full = "$pkg/io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService"
        val short = "$pkg/.feature.homebutton.PureGHomeAccessibilityService"

        assertTrue(HomeButtonServiceParser.isServiceEnabled(full, true, full, short))
        assertFalse(
            "serviço listado mas master desligado não conta como ativo",
            HomeButtonServiceParser.isServiceEnabled(full, false, full, short),
        )
        assertFalse(HomeButtonServiceParser.isServiceEnabled("", true, full, short))
    }

    @Test
    fun `isStockLauncherHomeEvent deteta launcher stock e ignora definicoes ou subtelas`() {
        val resolvedHome = setOf(
            "com.google.android.apps.tv.launcherx/com.google.android.apps.tv.launcherx.home.HomeActivity",
        )

        assertTrue(
            HomeButtonServiceParser.isStockLauncherHomeEvent(
                packageName = "com.google.android.apps.tv.launcherx",
                className = "com.google.android.apps.tv.launcherx.home.HomeActivity",
                resolvedHomeComponents = resolvedHome,
                selfPackageName = selfPkg,
            ),
        )
        assertTrue(
            HomeButtonServiceParser.isStockLauncherHomeEvent(
                packageName = "com.google.android.apps.tv.launcherx",
                className = ".home.VanillaModeHomeActivity",
                resolvedHomeComponents = resolvedHome,
                selfPackageName = selfPkg,
            ),
        )
        assertFalse(
            HomeButtonServiceParser.isStockLauncherHomeEvent(
                packageName = "com.google.android.apps.tv.launcherx",
                className = "com.google.android.apps.tv.launcherx.dashboard.DashboardHandler",
                resolvedHomeComponents = resolvedHome,
                selfPackageName = selfPkg,
            ),
        )
        assertFalse(
            HomeButtonServiceParser.isStockLauncherHomeEvent(
                packageName = "com.android.tv.settings",
                className = "com.android.tv.settings.system.FallbackHome",
                resolvedHomeComponents = setOf("com.android.tv.settings/com.android.tv.settings.system.FallbackHome"),
                selfPackageName = selfPkg,
            ),
        )
        assertFalse(
            HomeButtonServiceParser.isStockLauncherHomeEvent(
                packageName = selfPkg,
                className = "io.pureg.launcher.MainActivity",
                resolvedHomeComponents = resolvedHome,
                selfPackageName = selfPkg,
            ),
        )
    }
}
