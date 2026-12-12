package io.pureg.launcher.feature.widgets

/** Widgets reais embutidos (nunca fictícios): os 6 cartões do separador Widgets. */
enum class BuiltinWidgetId(val storedValue: String) {
    CLOCK("CLOCK"),
    WEATHER("WEATHER"),
    MEDIA("MEDIA"),
    NETWORK("NETWORK"),
    STORAGE("STORAGE"),
    RAM("RAM"),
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
 */
object WidgetLayoutPolicy {

    val defaultLayout: List<WidgetLayoutEntry> = BuiltinWidgetId.entries.map { WidgetLayoutEntry(it) }

    fun normalize(storedOrder: List<String>, storedDisabled: Set<String>, storedSizes: Map<String, String>): List<WidgetLayoutEntry> {
        val byId = BuiltinWidgetId.entries.associateBy { it }
        val ordered = mutableListOf<BuiltinWidgetId>()
        storedOrder.forEach { raw ->
            BuiltinWidgetId.fromStored(raw)?.let { id -> if (id !in ordered) ordered += id }
        }
        BuiltinWidgetId.entries.forEach { id -> if (id !in ordered) ordered += id }
        return ordered.map { id ->
            WidgetLayoutEntry(
                id = id,
                enabled = id.storedValue.uppercase() !in storedDisabled.map { it.uppercase() }.toSet(),
                size = WidgetSize.fromStored(storedSizes[id.storedValue] ?: storedSizes[id.storedValue.uppercase()]),
            )
        }.also { check(it.map { e -> e.id }.distinct().size == BuiltinWidgetId.entries.size) }
        @Suppress("UNUSED_EXPRESSION") byId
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
