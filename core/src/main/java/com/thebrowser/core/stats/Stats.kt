package com.thebrowser.core.stats

import com.thebrowser.core.shield.ShieldEventKind
import kotlinx.serialization.Serializable

/** Real counters only. Nothing is estimated; a counter moves only when the browser actually acted. */
@Serializable
data class ProtectionStats(
    val since: Long = System.currentTimeMillis(),
    val total: Map<String, Long> = emptyMap(),
    val days: Map<String, Map<String, Long>> = emptyMap(), // yyyy-MM-dd → kind → count
) {
    fun record(kind: ShieldEventKind, n: Long = 1): ProtectionStats = recordAll(mapOf(kind to n))

    /** One copy for a whole batch of events (a busy page can block dozens of requests per second). */
    fun recordAll(counts: Map<ShieldEventKind, Long>): ProtectionStats {
        if (counts.isEmpty()) return this
        val day = today()
        val d = days[day].orEmpty().toMutableMap()
        val t = total.toMutableMap()
        for ((kind, n) in counts) {
            d[kind.name] = (d[kind.name] ?: 0) + n
            t[kind.name] = (t[kind.name] ?: 0) + n
        }
        // keep 90 days; only sort when there is actually something to prune
        val merged = days + (day to d)
        val kept = if (merged.size > 90) merged.toSortedMap().entries.toList().takeLast(90).associate { it.key to it.value } else merged
        return copy(total = t, days = kept)
    }

    fun totalOf(kind: ShieldEventKind) = total[kind.name] ?: 0L
    fun todayOf(kind: ShieldEventKind) = days[today()]?.get(kind.name) ?: 0L
    fun totalAll(vararg kinds: ShieldEventKind) = kinds.sumOf { totalOf(it) }
    fun todayAll(vararg kinds: ShieldEventKind) = kinds.sumOf { todayOf(it) }

    companion object {
        fun today(): String = java.time.LocalDate.now().toString() // ISO yyyy-MM-dd, no formatter allocation
    }
}

/** Per-page counters shown in the current-website panel; reset on every top-level navigation. */
data class PageShield(
    val counts: Map<ShieldEventKind, Int> = emptyMap(),
    val upgradedToHttps: Boolean = false,
    val blockedHosts: Set<String> = emptySet(),
) {
    fun with(kind: ShieldEventKind, host: String): PageShield =
        copy(counts = counts + (kind to ((counts[kind] ?: 0) + 1)), blockedHosts = if (blockedHosts.size < 200) blockedHosts + host else blockedHosts)

    fun withAll(events: List<Pair<ShieldEventKind, String>>): PageShield {
        if (events.isEmpty()) return this
        val c = counts.toMutableMap()
        val h = blockedHosts.toMutableSet()
        for ((kind, host) in events) {
            c[kind] = (c[kind] ?: 0) + 1
            if (h.size < 200 && host.isNotEmpty()) h += host
        }
        return copy(counts = c, blockedHosts = h)
    }

    fun of(kind: ShieldEventKind) = counts[kind] ?: 0
}
