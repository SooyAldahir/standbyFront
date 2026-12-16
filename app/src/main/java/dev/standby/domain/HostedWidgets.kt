package dev.standby.domain

const val MAX_HOSTED_WIDGETS = 4

enum class WidgetStackSide { Left, Right }

fun serializeHostedIds(ids: List<Int>): String =
    ids.filter { it > 0 }.distinct().joinToString(separator = ",")

/**
 * Parses a comma-separated list of app widget ids, ignoring non-numeric tokens and values <= 0,
 * and removing duplicates while preserving order.
 */
fun parseHostedIds(raw: String?): List<Int> {
    if (raw.isNullOrBlank()) return emptyList()
    val seen = LinkedHashSet<Int>()
    raw.split(',').forEach { token ->
        val id = token.trim().toIntOrNull()
        if (id != null && id > 0) seen += id
    }
    return seen.toList()
}

fun canAddHostedWidget(left: List<Int>, right: List<Int>): Boolean =
    left.size + right.size < MAX_HOSTED_WIDGETS

fun pruneHostedIds(ids: List<Int>, existing: Set<Int>): List<Int> =
    ids.distinct().filter { it > 0 && it in existing }

fun moveHostedUp(ids: List<Int>, id: Int): List<Int> {
    val normalized = ids.distinct()
    val index = normalized.indexOf(id)
    if (index <= 0) return normalized
    return normalized.toMutableList().apply {
        val previous = this[index - 1]
        this[index - 1] = id
        this[index] = previous
    }
}

fun moveHostedDown(ids: List<Int>, id: Int): List<Int> {
    val normalized = ids.distinct()
    val index = normalized.indexOf(id)
    if (index < 0 || index >= normalized.lastIndex) return normalized
    return normalized.toMutableList().apply {
        val next = this[index + 1]
        this[index + 1] = id
        this[index] = next
    }
}

fun isSamsungProvider(packageName: String): Boolean =
    packageName.startsWith("com.samsung.") || packageName.startsWith("com.sec.")

fun <T> samsungFirst(
    items: List<T>,
    packageOf: (T) -> String,
    labelOf: (T) -> String,
): List<T> = items.sortedWith(
    compareBy<T> { !isSamsungProvider(packageOf(it)) }
        .thenComparator { a, b -> labelOf(a).compareTo(labelOf(b), ignoreCase = true) },
)
