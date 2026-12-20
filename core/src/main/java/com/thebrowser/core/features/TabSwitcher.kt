package com.thebrowser.core.features

import com.thebrowser.core.atc.AirTrafficControl
import com.thebrowser.core.model.Tab

/** Pure logic behind the grid/list/tablet tab switcher: search, sort, multi-select, duplicate, keyboard navigation. */
object TabSwitcher {
    fun domainOf(t: Tab): String = AirTrafficControl.hostOf(t.url)?.removePrefix("www.") ?: ""

    fun filter(tabs: List<Tab>, query: String): List<Tab> {
        val q = query.trim().lowercase(); if (q.isEmpty()) return tabs
        return tabs.filter { it.displayTitle.lowercase().contains(q) || it.url.lowercase().contains(q) }
    }

    fun sort(tabs: List<Tab>, mode: String): List<Tab> = when (mode) {
        "title" -> tabs.sortedBy { it.displayTitle.lowercase() }
        "domain" -> tabs.sortedWith(compareBy({ domainOf(it) }, { it.displayTitle.lowercase() }))
        "opened" -> tabs                                             // list order = order opened
        else -> tabs.sortedByDescending { it.lastActive }            // recent
    }

    fun visible(tabs: List<Tab>, query: String, sortMode: String): List<Tab> = sort(filter(tabs.filter { !it.hidden }, query), sortMode)

    /** A copy with a new id, opened right after the original, never pinned/favourite (those stay unique). */
    fun duplicate(t: Tab, newId: String, now: Long): Tab = t.copy(id = newId, pinned = false, favourite = false, temporary = t.temporary, lastActive = now)

    data class Selection(val ids: Set<String> = emptySet()) {
        val active get() = ids.isNotEmpty()
        fun toggle(id: String) = Selection(if (id in ids) ids - id else ids + id)
        fun selectAll(all: List<Tab>) = Selection(all.map { it.id }.toSet())
        fun clear() = Selection()
        fun retain(existing: List<Tab>) = Selection(ids.intersect(existing.map { it.id }.toSet()))
    }

    enum class Key { Left, Right, Up, Down, Home, End }

    /** Next focused index in a grid with [columns] columns (1 for a list). Stays inside the list; never wraps unexpectedly. */
    fun move(index: Int, key: Key, count: Int, columns: Int): Int {
        if (count <= 0) return -1
        val cols = columns.coerceAtLeast(1)
        val i = index.coerceIn(0, count - 1)
        return when (key) {
            Key.Left -> (i - 1).coerceAtLeast(0)
            Key.Right -> (i + 1).coerceAtMost(count - 1)
            Key.Up -> if (i - cols >= 0) i - cols else i
            Key.Down -> if (i + cols <= count - 1) i + cols else i
            Key.Home -> 0
            Key.End -> count - 1
        }
    }

    /** Number of grid columns for a width in dp: 2 on phones, more on tablets/foldables. */
    fun columnsFor(widthDp: Int): Int = when { widthDp >= 1200 -> 5; widthDp >= 900 -> 4; widthDp >= 600 -> 3; else -> 2 }
}
