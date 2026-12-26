package com.thebrowser.core.recap

import java.time.LocalDate

/** Everything recorded between two days (or all time), added up for the Hydrogen Recap overview. */
data class RecapTotals(
    val daysActive: Int, val ms: Long, val pages: Int, val sessions: Int, val longestSessionMs: Long,
    val searches: Int, val bookmarks: Int, val downloads: Int, val tabsOpened: Int, val peakTabs: Int,
    val sites: List<Pair<String, Int>>,        // website → pages, most visited first
    val categories: List<Pair<String, Int>>,
    val engines: List<Pair<String, Int>>,
) {
    companion object {
        /** [days] is how far back to look, counting [today]; null means all time. */
        fun of(data: RecapData, today: LocalDate, days: Int?): RecapTotals {
            val first = days?.let { today.minusDays(it - 1L).toString() }
            val picked = data.days.filterKeys { first == null || (it >= first && it <= today.toString()) }.values
            fun merged(f: (DayAgg) -> Map<String, Int>): List<Pair<String, Int>> {
                val m = HashMap<String, Int>()
                picked.forEach { d -> f(d).forEach { (k, v) -> m[k] = (m[k] ?: 0) + v } }
                return m.toList().sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
            }
            return RecapTotals(
                daysActive = picked.count { it.pages > 0 }, ms = picked.sumOf { it.ms }, pages = picked.sumOf { it.pages },
                sessions = picked.sumOf { it.sessions }, longestSessionMs = picked.maxOfOrNull { it.longestSessionMs } ?: 0L,
                searches = picked.sumOf { it.searches }, bookmarks = picked.sumOf { it.bookmarks }, downloads = picked.sumOf { it.downloads },
                tabsOpened = picked.sumOf { it.tabsOpened }, peakTabs = picked.maxOfOrNull { it.peakTabs } ?: 0,
                sites = merged { it.hosts }, categories = merged { it.categories }, engines = merged { it.engines },
            )
        }
    }
}
