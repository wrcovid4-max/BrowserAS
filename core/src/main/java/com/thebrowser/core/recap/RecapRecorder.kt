package com.thebrowser.core.recap

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Records real browser events into [RecapData]. Pure functions: pass in the clock and zone, get a new [RecapData].
 * The caller must not call these for private tabs, and should skip everything when [RecapData.enabled] is false
 * (each function also checks it).
 */
object RecapRecorder {
    private fun dayKey(ms: Long, zone: ZoneId): String = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toString()
    private fun hourOf(ms: Long, zone: ZoneId): Int = Instant.ofEpochMilli(ms).atZone(zone).hour

    private fun <K> Map<K, Int>.bump(k: K, n: Int = 1): Map<K, Int> = this + (k to ((this[k] ?: 0) + n))

    private inline fun RecapData.editDay(day: String, f: (DayAgg) -> DayAgg): RecapData =
        copy(days = days + (day to f(days[day] ?: DayAgg())))

    /** Hours 22:00–04:59 are "night", 05:00–11:59 are "morning". */
    fun isNight(hour: Int) = hour >= 22 || hour < 5
    fun isMorning(hour: Int) = hour in 5..11

    /** Finishes the open session (if any): credits its last page, and counts night/morning/long/longest and tab stats. */
    internal fun RecapData.closeSessionIn(zone: ZoneId): RecapData {
        val s = open ?: return this
        val startDay = dayKey(s.start, zone)
        val lastDay = dayKey(s.last, zone)
        val dur = (s.last - s.start) + LAST_PAGE_CREDIT_MS
        var d = this
        d = d.editDay(lastDay) { it.copy(ms = it.ms + LAST_PAGE_CREDIT_MS) }
        d = d.editDay(startDay) {
            it.copy(
                nightSessions = it.nightSessions + if (isNight(s.startHour)) 1 else 0,
                morningSessions = it.morningSessions + if (isMorning(s.startHour)) 1 else 0,
                longSessions = it.longSessions + if (dur > LONG_SESSION_MS) 1 else 0,
                longestSessionMs = maxOf(it.longestSessionMs, dur),
                tabSum = it.tabSum + s.peakTabs,
            )
        }
        return d.copy(open = null)
    }

    /** Call when the app goes to the background or starts: closes a session that has been idle for [SESSION_GAP_MS]. */
    fun closeIdle(d: RecapData, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): RecapData {
        val s = d.open ?: return d
        return if (nowMs - s.last >= SESSION_GAP_MS) d.closeSessionIn(zone) else d
    }

    /** Force-close, e.g. when the user clears recap data or exports it. */
    fun closeNow(d: RecapData, zone: ZoneId = ZoneId.systemDefault()): RecapData = d.closeSessionIn(zone)

    fun visit(d0: RecapData, rawHost: String, tabCount: Int, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): RecapData {
        if (!d0.enabled) return d0
        val host = SiteCategories.normalise(rawHost)
        if (host.isEmpty()) return d0
        var d = d0
        val prev = d.open
        if (prev != null && nowMs - prev.last >= SESSION_GAP_MS) d = d.closeSessionIn(zone)
        val day = dayKey(nowMs, zone)
        val hour = hourOf(nowMs, zone).toString()
        val cat = SiteCategories.categoryOf(host)
        val isNew = host !in d.firstSeen && d.firstSeen.size < MAX_TRACKED_HOSTS
        val firstSeen = if (isNew) d.firstSeen + (host to day) else d.firstSeen

        // dwell credit for the previous page of an ongoing session
        val cur = d.open
        d = if (cur != null) {
            val credit = minOf(nowMs - cur.last, DWELL_CAP_MS).coerceAtLeast(0)
            d.editDay(dayKey(cur.last, zone)) { it.copy(ms = it.ms + credit) }
                .copy(open = cur.copy(last = nowMs, pages = cur.pages + 1, peakTabs = maxOf(cur.peakTabs, tabCount)))
        } else {
            d.editDay(day) { it.copy(sessions = it.sessions + 1) }
                .copy(open = OpenSession(start = nowMs, last = nowMs, pages = 1, peakTabs = maxOf(1, tabCount), startHour = hour.toInt()))
        }
        d = d.editDay(day) { a ->
            val hostsMap = if (a.hosts.containsKey(host) || a.hosts.size < MAX_HOSTS_PER_DAY) a.hosts.bump(host) else a.hosts
            a.copy(
                pages = a.pages + 1,
                hosts = hostsMap,
                hours = a.hours.bump(hour),
                categories = a.categories.bump(cat),
                peakTabs = maxOf(a.peakTabs, tabCount),
                newHosts = if (isNew && a.newHosts.size < MAX_HOSTS_PER_DAY) a.newHosts + host else a.newHosts,
            )
        }
        return d.copy(firstSeen = firstSeen, firstUse = if (d.firstUse == 0L) nowMs else d.firstUse)
    }

    fun search(d: RecapData, engine: String, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): RecapData {
        if (!d.enabled) return d
        val e = engine.ifBlank { "unknown" }.lowercase()
        return d.editDay(dayKey(nowMs, zone)) { it.copy(searches = it.searches + 1, engines = it.engines.bump(e)) }
            .let { if (it.firstUse == 0L) it.copy(firstUse = nowMs) else it }
    }

    fun bookmark(d: RecapData, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): RecapData =
        if (!d.enabled) d else d.editDay(dayKey(nowMs, zone)) { it.copy(bookmarks = it.bookmarks + 1) }

    fun download(d: RecapData, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): RecapData =
        if (!d.enabled) d else d.editDay(dayKey(nowMs, zone)) { it.copy(downloads = it.downloads + 1) }

    fun tabOpened(d: RecapData, tabCount: Int, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): RecapData {
        if (!d.enabled) return d
        val o = d.open?.let { it.copy(peakTabs = maxOf(it.peakTabs, tabCount)) }
        return d.editDay(dayKey(nowMs, zone)) { it.copy(tabsOpened = it.tabsOpened + 1, peakTabs = maxOf(it.peakTabs, tabCount)) }.copy(open = o)
    }

    fun markWeeklyOpened(d: RecapData, weekKey: String, year: Int): RecapData {
        val list = d.weeklyOpened[year.toString()].orEmpty()
        return if (weekKey in list) d else d.copy(weeklyOpened = d.weeklyOpened + (year.toString() to (list + weekKey)))
    }

    fun markAnnualOpened(d: RecapData, year: Int): RecapData = if (year in d.annualOpened) d else d.copy(annualOpened = d.annualOpened + year)

    /** Everything about recaps can be wiped without touching history, bookmarks or passwords. */
    fun clearAll(d: RecapData): RecapData = RecapData(enabled = d.enabled)

    internal fun parse(day: String): LocalDate = LocalDate.parse(day)
}
