package io.pureg.launcher.feature.widgets

/** Widgets reais embutidos (nunca fictícios): os 2 cartões do separador Widgets. */
enum class BuiltinWidgetId(val storedValue: String) {
    SYSTEM_NETWORK("SYSTEM_NETWORK"),
    DNS("DNS"),
    ;

    companion object {
        fun fromStored(raw: String?): BuiltinWidgetId? =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) }
    }
}

enum class WidgetSize(val storedValue: String) {
    COMPACT("COMPACT"),
    WIDE("WIDE"),
    ;

    companion object {
        fun fromStored(raw: String?): WidgetSize = when (raw?.uppercase()) {
            "WIDE", "LARGO", "2X1" -> WIDE
            else -> COMPACT
        }
    }
}

data class WidgetLayoutEntry(
    val id: BuiltinWidgetId,
    val enabled: Boolean = true,
    val size: WidgetSize = WidgetSize.COMPACT,
)

/**
 * Política pura (testável) de ordem/visibilidade/tamanho dos widgets embutidos.
 * Persistência tolerante: IDs desconhecidos são ignorados e faltas entram no fim.
 *
 * Migração retrocompatível do catálogo antigo (6 widgets → 2 widgets):
 * - `CLOCK`, `WEATHER` e `MEDIA` são descartados sem crash (continuam vivos no
 *   `HomeScreen`, na Ilha Dinâmica e no Screensaver);
 * - `RAM` e `STORAGE` fundem-se no widget unificado [BuiltinWidgetId.SYSTEM_NETWORK]
 *   (uma única vez, ativado se qualquer um dos dois estava ativo);
 * - `NETWORK` passa a ser [BuiltinWidgetId.DNS] preservando ordem/tamanho/estado;
 * - chaves novas (`SYSTEM_NETWORK`/`DNS`) têm sempre prioridade sobre as antigas.
 */
object WidgetLayoutPolicy {

    val defaultLayout: List<WidgetLayoutEntry> = BuiltinWidgetId.entries.map { WidgetLayoutEntry(it) }

    private const val LEGACY_RAM = "RAM"
    private const val LEGACY_STORAGE = "STORAGE"
    private const val LEGACY_NETWORK = "NETWORK"

    fun normalize(storedOrder: List<String>, storedDisabled: Set<String>, storedSizes: Map<String, String>): List<WidgetLayoutEntry> {
        val disabled = storedDisabled.map { it.uppercase() }.toSet()
        fun isActive(stored: String) = stored.uppercase() !in disabled

        val orderKeys = storedOrder.map { it.uppercase() }
        val legacyRamKeys = orderKeys.filter { it == LEGACY_RAM || it == LEGACY_STORAGE }.toSet()
        val hasLegacyNetwork = LEGACY_NETWORK in orderKeys
        val hasNewSystem = BuiltinWidgetId.SYSTEM_NETWORK.storedValue.uppercase() in orderKeys
        val hasNewDns = BuiltinWidgetId.DNS.storedValue.uppercase() in orderKeys
        val isLegacyLayout = legacyRamKeys.isNotEmpty() || hasLegacyNetwork

        val enabledById = mutableMapOf<BuiltinWidgetId, Boolean>().apply {
            put(BuiltinWidgetId.SYSTEM_NETWORK, isActive(BuiltinWidgetId.SYSTEM_NETWORK.storedValue))
            put(BuiltinWidgetId.DNS, isActive(BuiltinWidgetId.DNS.storedValue))
            if (legacyRamKeys.isNotEmpty() && !hasNewSystem) {
                put(BuiltinWidgetId.SYSTEM_NETWORK, legacyRamKeys.any { isActive(it) })
            }
            if (hasLegacyNetwork && !hasNewDns) {
                put(BuiltinWidgetId.DNS, isActive(LEGACY_NETWORK))
            }
        }

        fun sizeFor(id: BuiltinWidgetId, legacyKey: String?): WidgetSize {
            storedSizes[id.storedValue]?.let { return WidgetSize.fromStored(it) }
            legacyKey?.let { legacy ->
                val legacySize = storedSizes.entries
                    .firstOrNull { it.key.uppercase() == legacy }
                    ?.value
                if (legacySize != null) return WidgetSize.fromStored(legacySize)
            }
            return WidgetSize.COMPACT
        }

        val systemSize: WidgetSize = if (hasNewSystem || legacyRamKeys.isEmpty()) {
            sizeFor(BuiltinWidgetId.SYSTEM_NETWORK, null)
        } else {
            val mergedWide = legacyRamKeys.any { legacy ->
                storedSizes.entries.any { it.key.uppercase() == legacy && it.value.uppercase() == "WIDE" }
            }
            if (mergedWide) WidgetSize.WIDE else sizeFor(BuiltinWidgetId.SYSTEM_NETWORK, null)
        }

        val ordered = mutableListOf<BuiltinWidgetId>()
        var systemPlaced = false
        for (raw in storedOrder) {
            val key = raw.uppercase()
            val mapped = when {
                BuiltinWidgetId.fromStored(key) != null -> BuiltinWidgetId.fromStored(key)
                key == LEGACY_RAM || key == LEGACY_STORAGE -> BuiltinWidgetId.SYSTEM_NETWORK
                key == LEGACY_NETWORK -> BuiltinWidgetId.DNS
                // CLOCK / WEATHER / MEDIA e IDs verdadeiramente desconhecidos: ignorados.
                else -> null
            } ?: continue
            if (mapped == BuiltinWidgetId.SYSTEM_NETWORK) {
                if (systemPlaced) continue
                systemPlaced = true
            }
            if (mapped !in ordered) ordered += mapped
        }
        BuiltinWidgetId.entries.forEach { id -> if (id !in ordered) ordered += id }

        val layout = ordered.map { id ->
            WidgetLayoutEntry(
                id = id,
                enabled = enabledById.getValue(id),
                size = when (id) {
                    BuiltinWidgetId.SYSTEM_NETWORK -> systemSize
                    BuiltinWidgetId.DNS -> sizeFor(id, if (hasNewDns) null else LEGACY_NETWORK)
                },
            )
        }
        // Nunca deixar o ecrã vazio após a migração de um layout antigo; no formato
        // novo, desativar ambos os widgets é uma escolha válida (estado vazio desenhado).
        if (isLegacyLayout && layout.none { it.enabled }) {
            check(layout.map { it.id }.distinct().size == BuiltinWidgetId.entries.size)
            return layout.map { entry ->
                if (entry.id == BuiltinWidgetId.SYSTEM_NETWORK) entry.copy(enabled = true) else entry
            }
        }
        check(layout.map { it.id }.distinct().size == BuiltinWidgetId.entries.size)
        return layout
    }

    fun encodeOrder(layout: List<WidgetLayoutEntry>): List<String> = layout.map { it.id.storedValue }

    fun encodeDisabled(layout: List<WidgetLayoutEntry>): Set<String> =
        layout.filter { !it.enabled }.map { it.id.storedValue }.toSet()

    fun encodeSizes(layout: List<WidgetLayoutEntry>): Map<String, String> =
        layout.associate { it.id.storedValue to it.size.storedValue }

    fun move(layout: List<WidgetLayoutEntry>, fromIndex: Int, toIndex: Int): List<WidgetLayoutEntry> {
        if (fromIndex !in layout.indices || toIndex !in layout.indices || fromIndex == toIndex) return layout
        val copy = layout.toMutableList()
        val item = copy.removeAt(fromIndex)
        copy.add(toIndex, item)
        return copy
    }

    fun reset(): List<WidgetLayoutEntry> = defaultLayout
}
