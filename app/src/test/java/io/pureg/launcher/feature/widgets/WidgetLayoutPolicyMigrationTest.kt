package io.pureg.launcher.feature.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Migração retrocompatível do catálogo de widgets (6 antigos → 2 novos):
 * Relógio/Meteorologia/A Tocar Agora são descartados; RAM e Armazenamento fundem-se
 * no widget unificado «Sistema & Rede»; o ecrã nunca fica vazio.
 */
class WidgetLayoutPolicyMigrationTest {

    private val legacyDefaultOrder = listOf("CLOCK", "WEATHER", "MEDIA", "NETWORK", "STORAGE", "RAM")

    @Test
    fun `layout por omissao tem apenas Sistema e Rede e DNS ativos`() {
        val layout = WidgetLayoutPolicy.defaultLayout
        assertEquals(listOf(BuiltinWidgetId.SYSTEM_NETWORK, BuiltinWidgetId.DNS), layout.map { it.id })
        assertTrue(layout.all { it.enabled })
    }

    @Test
    fun `catalogo antigo com 6 widgets migra para 2 sem duplicados e sem crash`() {
        val layout = WidgetLayoutPolicy.normalize(legacyDefaultOrder, emptySet(), emptyMap())
        assertEquals(listOf(BuiltinWidgetId.DNS, BuiltinWidgetId.SYSTEM_NETWORK), layout.map { it.id })
        assertTrue(layout.all { it.enabled })
    }

    @Test
    fun `CLOCK WEATHER e MEDIA sao ignorados sem crash`() {
        val layout = WidgetLayoutPolicy.normalize(
            storedOrder = listOf("CLOCK", "WEATHER", "MEDIA", "RAM"),
            storedDisabled = setOf("CLOCK", "WEATHER"),
            storedSizes = mapOf("CLOCK" to "WIDE", "WEATHER" to "WIDE", "MEDIA" to "WIDE"),
        )
        // O layout antigo não mencionava NETWORK: o DNS entra ativado por omissão,
        // logo o ecrã nunca fica vazio após descartar os 3 widgets removidos.
        assertEquals(
            listOf(BuiltinWidgetId.SYSTEM_NETWORK, BuiltinWidgetId.DNS),
            layout.filter { it.enabled }.map { it.id },
        )
        assertFalse(layout.any { it.size == WidgetSize.WIDE && it.id == BuiltinWidgetId.SYSTEM_NETWORK })
    }

    @Test
    fun `RAM e STORAGE fundem-se num unico widget Sistema e Rede`() {
        val layout = WidgetLayoutPolicy.normalize(
            storedOrder = listOf("NETWORK", "STORAGE", "RAM"),
            storedDisabled = setOf("RAM"),
            storedSizes = mapOf("STORAGE" to "WIDE"),
        )
        val systemEntries = layout.filter { it.id == BuiltinWidgetId.SYSTEM_NETWORK }
        assertEquals(1, systemEntries.size)
        assertTrue(systemEntries.single().enabled)
        assertTrue(systemEntries.single().size == WidgetSize.WIDE)
    }

    @Test
    fun `RAM e STORAGE ambos desativados deixam Sistema e Rede desativado`() {
        val layout = WidgetLayoutPolicy.normalize(
            storedOrder = legacyDefaultOrder,
            storedDisabled = setOf("RAM", "STORAGE"),
            storedSizes = emptyMap(),
        )
        assertFalse(layout.first { it.id == BuiltinWidgetId.SYSTEM_NETWORK }.enabled)
        assertTrue(layout.first { it.id == BuiltinWidgetId.DNS }.enabled)
    }

    @Test
    fun `NETWORK migrado para DNS preserva estado desativado e tamanho largo`() {
        val layout = WidgetLayoutPolicy.normalize(
            storedOrder = legacyDefaultOrder,
            storedDisabled = setOf("NETWORK"),
            storedSizes = mapOf("NETWORK" to "WIDE"),
        )
        val dns = layout.first { it.id == BuiltinWidgetId.DNS }
        assertFalse(dns.enabled)
        assertTrue(dns.size == WidgetSize.WIDE)
    }

    @Test
    fun `layout migrado nunca deixa o ecra vazio`() {
        val layout = WidgetLayoutPolicy.normalize(
            storedOrder = legacyDefaultOrder,
            storedDisabled = setOf("CLOCK", "WEATHER", "MEDIA", "NETWORK", "STORAGE", "RAM"),
            storedSizes = emptyMap(),
        )
        assertTrue(layout.any { it.enabled })
        assertTrue(layout.first { it.id == BuiltinWidgetId.SYSTEM_NETWORK }.enabled)
        assertFalse(layout.first { it.id == BuiltinWidgetId.DNS }.enabled)
    }

    @Test
    fun `formato novo tem prioridade e faz round-trip com encode`() {
        val layout = listOf(
            WidgetLayoutEntry(BuiltinWidgetId.DNS, enabled = true, size = WidgetSize.WIDE),
            WidgetLayoutEntry(BuiltinWidgetId.SYSTEM_NETWORK, enabled = false, size = WidgetSize.COMPACT),
        )
        val restored = WidgetLayoutPolicy.normalize(
            storedOrder = WidgetLayoutPolicy.encodeOrder(layout),
            storedDisabled = WidgetLayoutPolicy.encodeDisabled(layout),
            storedSizes = WidgetLayoutPolicy.encodeSizes(layout),
        )
        assertEquals(layout, restored)
    }

    @Test
    fun `IDs desconhecidos e listas vazias caem no layout por omissao`() {
        val layout = WidgetLayoutPolicy.normalize(listOf("BOGUS", "CLOCK"), setOf("BOGUS"), mapOf("BOGUS" to "WIDE"))
        assertEquals(WidgetLayoutPolicy.defaultLayout, layout)
        assertEquals(WidgetLayoutPolicy.defaultLayout, WidgetLayoutPolicy.normalize(emptyList(), emptySet(), emptyMap()))
    }

    @Test
    fun `move e reset continuam a funcionar`() {
        val layout = WidgetLayoutPolicy.defaultLayout
        val moved = WidgetLayoutPolicy.move(layout, 1, 0)
        assertEquals(BuiltinWidgetId.DNS, moved.first().id)
        assertEquals(layout, WidgetLayoutPolicy.move(layout, 0, 0))
        assertEquals(WidgetLayoutPolicy.defaultLayout, WidgetLayoutPolicy.reset())
    }
}
