package ru.hameleonlab.reminders.domain

data class EventLayout<T>(
    val item: T,
    val column: Int,
    val columns: Int,
    val startMinute: Int,
    val endMinute: Int
)

private class ClusterEntry<T>(
    val item: T,
    val start: Int,
    val end: Int,
    var column: Int = 0,
    var columns: Int = 1
)

/**
 * Assigns non-overlapping columns to items that overlap in time,
 * so that overlapping items are shown side by side.
 */
fun <T> layoutOverlaps(
    items: List<T>,
    startOf: (T) -> Int,
    endOf: (T) -> Int
): List<EventLayout<T>> {
    if (items.isEmpty()) return emptyList()
    val sorted = items.sortedWith(compareBy<T> { startOf(it) }.thenByDescending { endOf(it) })
    val entries = sorted.map { ClusterEntry(it, startOf(it), endOf(it)) }.toMutableList()

    var clusterStart = 0
    var clusterMaxEnd = -1
    var columnEnds = ArrayList<Int>()

    fun closeCluster(endExclusive: Int) {
        val cols = columnEnds.size.coerceAtLeast(1)
        for (k in clusterStart until endExclusive) entries[k].columns = cols
        columnEnds = ArrayList()
    }

    for (i in entries.indices) {
        val entry = entries[i]
        if (i == 0 || entry.start >= clusterMaxEnd) {
            if (i > 0) closeCluster(i)
            clusterStart = i
            clusterMaxEnd = entry.end
        } else {
            clusterMaxEnd = maxOf(clusterMaxEnd, entry.end)
        }
        var placed = false
        for (c in columnEnds.indices) {
            if (columnEnds[c] <= entry.start) {
                columnEnds[c] = entry.end
                entry.column = c
                placed = true
                break
            }
        }
        if (!placed) {
            columnEnds.add(entry.end)
            entry.column = columnEnds.size - 1
        }
    }
    closeCluster(entries.size)
    return entries.map { EventLayout(it.item, it.column, it.columns, it.start, it.end) }
}
