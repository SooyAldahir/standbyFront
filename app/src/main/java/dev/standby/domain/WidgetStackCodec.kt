package dev.standby.domain

import dev.standby.domain.model.WidgetType

fun serializeWidgetStack(widgets: List<WidgetType>): String =
    widgets.distinct().joinToString(separator = ",") { it.name }

/**
 * Parses a comma-separated list of [WidgetType] names, ignoring blank or unknown entries
 * and removing duplicates while preserving order.
 */
fun parseWidgetStack(raw: String): List<WidgetType> {
    if (raw.isBlank()) return emptyList()
    val byName = WidgetType.entries.associateBy(WidgetType::name)
    val seen = LinkedHashSet<WidgetType>()
    raw.split(',').forEach { token ->
        val widget = byName[token.trim()]
        if (widget != null) seen += widget
    }
    return seen.toList()
}

fun toggleWidgetInStack(stack: List<WidgetType>, widget: WidgetType): List<WidgetType> {
    val normalized = stack.distinct()
    return if (widget in normalized) {
        normalized.filterNot { it == widget }
    } else {
        normalized + widget
    }
}

fun moveWidgetUp(stack: List<WidgetType>, widget: WidgetType): List<WidgetType> {
    val normalized = stack.distinct()
    val index = normalized.indexOf(widget)
    if (index <= 0) return normalized
    return normalized.toMutableList().apply {
        val previous = this[index - 1]
        this[index - 1] = widget
        this[index] = previous
    }
}

fun moveWidgetDown(stack: List<WidgetType>, widget: WidgetType): List<WidgetType> {
    val normalized = stack.distinct()
    val index = normalized.indexOf(widget)
    if (index < 0 || index >= normalized.lastIndex) return normalized
    return normalized.toMutableList().apply {
        val next = this[index + 1]
        this[index + 1] = widget
        this[index] = next
    }
}
