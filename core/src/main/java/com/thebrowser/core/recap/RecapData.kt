package com.thebrowser.core.recap

import kotlinx.serialization.Serializable

/**
 * Hydrogen Weekly / Annual recap data.
 *
 * Why a separate store: browsing history is capped and users clear it, so recaps keep their own small,
 * aggregated log (per day, per host). Nothing here is mock data: every counter is moved by a real browser event.
 * Private tabs never reach this store (the recorder is simply not called for them), so it cannot leak into
 * recaps, sync or exports.
 */
@Serializable
data class DayAgg(
    val pages: Int = 0,
    val ms: Long = 0,
    val sessions: Int = 0,
    val hosts: Map<String, Int> = emptyMap(),        // host → pages that day
    val hours: Map<String, Int> = emptyMap(),        // "0".."23" → pages
    val categories: Map<String, Int> = emptyMap(),   // category → pages
    val engines: Map<String, Int> = emptyMap(),      // search engine → searches
    val searches: Int = 0,
    val bookmarks: Int = 0,
    val downloads: Int = 0,
    val tabsOpened: Int = 0,
    val peakTabs: Int = 0,
    val newHosts: List<String> = emptyList(),
    val nightSessions: Int = 0,
    val morningSessions: Int = 0,
    val longSessions: Int = 0,        // sessions longer than 30 minutes
    val longestSessionMs: Long = 0,
    val tabSum: Int = 0,              // sum over sessions of the peak tab count (for "average tabs per session")
)

@Serializable
data class OpenSession(
    val start: Long,
    val last: Long,
    val pages: Int = 1,
    val peakTabs: Int = 1,
    val startHour: Int = 0,
)

@Serializable
data class RecapData(
    val version: Int = 1,
    val enabled: Boolean = true,
    val firstUse: Long = 0L,
    val days: Map<String, DayAgg> = emptyMap(),          // yyyy-MM-dd → aggregates
    val firstSeen: Map<String, String> = emptyMap(),     // host → first day seen
    val open: OpenSession? = null,
    val unlocked: Map<String, Long> = emptyMap(),        // badge id → unlock time
    val weeklyOpened: Map<String, List<String>> = emptyMap(), // year → week keys (Monday date) the user opened
    val annualOpened: List<Int> = emptyList(),
    val weeklyAnnounced: String = "",                    // last week key shown as "new" on the home banner
    val notifiedWeek: String = "",                       // last week a notification was sent for
    val annualHidden: Int = 0,                           // year whose home card the person dismissed
    val notifiedAnnual: Int = 0,                         // last year a notification was sent for
)

/** Gap between page loads that ends a browsing session. */
const val SESSION_GAP_MS = 30 * 60_000L
/** Credit for the last page of a session, and the cap on any single page's dwell time. */
const val LAST_PAGE_CREDIT_MS = 60_000L
const val DWELL_CAP_MS = 5 * 60_000L
const val LONG_SESSION_MS = 30 * 60_000L
const val MAX_TRACKED_HOSTS = 20_000
const val MAX_HOSTS_PER_DAY = 300
