package com.thebrowser.core.recap

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import kotlin.math.ln
import kotlin.math.roundToInt

data class Ranked(val name: String, val count: Int)

/** Numbers shared by the weekly and annual recaps, computed from the days inside a date range. */
data class PeriodStats(
    val from: LocalDate,
    val to: LocalDate,                  // inclusive
    val pages: Int,
    val sessions: Int,
    val ms: Long,
    val uniqueSites: Int,
    val activeDays: Int,
    val busiestDay: Pair<LocalDate, Int>?,
    val busiestHour: Pair<Int, Int>?,
    val topSites: List<Ranked>,          // by pages
    val topCategories: List<Ranked>,
    val mostRevisited: Ranked?,          // host seen on the most different days
    val topEngine: Ranked?,
    val searches: Int,
    val bookmarks: Int,
    val downloads: Int,
    val tabsOpened: Int,
    val peakTabs: Int,
    val newSites: List<String>,          // first seen in this period
    val revisitedSites: Int,             // seen in this period but first seen earlier
    val longestSessionMs: Long,
    val longSessions: Int,
    val nightSessions: Int,
    val morningSessions: Int,
    val avgTabsPerSession: Double,
) {
    val hasData get() = pages > 0
    val avgSessionMs get() = if (sessions == 0) 0L else ms / sessions
}

data class Change(val label: String, val current: Int, val previous: Int) {
    /** Null when the previous value is zero: a percentage of nothing is never invented. */
    val percent: Int? get() = if (previous <= 0) null else (((current - previous) * 100.0) / previous).roundToInt()
    val delta get() = current - previous
}

data class Comparison(val changes: List<Change>, val favouriteChanged: Boolean?, val previousFavourite: String?)

data class WeeklyRecap(
    val weekStart: LocalDate, val weekEnd: LocalDate, val weekOfYear: Int, val isoYear: Int,
    val stats: PeriodStats, val comparison: Comparison?, val personality: Personality?,
) {
    val key: String get() = weekStart.toString()
}

data class Award(val id: String, val title: String, val headline: String, val detail: String, val value: String)

data class AnnualRecap(
    val year: Int, val stats: PeriodStats,
    val longestStreak: Int, val avgDailyMs: Long,
    val busiestMonth: Pair<Int, Int>?,        // month number → pages
    val busiestWeekday: Pair<DayOfWeek, Int>?,
    val favouritePeriod: String?,
    val interestingNewSite: Ranked?,
    val categoryDiversity: Int, val diversityScore: Double,  // 0..1 normalised entropy
    val countries: List<String>,
    val comparison: Comparison?, val personality: Personality?, val awards: List<Award>,
)

enum class PersonalityType(val title: String, val blurb: String) {
    CURIOUS("The Curious Explorer", "You keep finding websites you have never seen before."),
    KNOWLEDGE("The Knowledge Seeker", "A large share of your time went to learning and reference sites."),
    MIDNIGHT("The Midnight Mind", "Most of your browsing happened after dark."),
    FIRST_LIGHT("The First Light", "Your browsing starts early, in the morning hours."),
    DIGITAL("The Digital Native", "Technology and innovation are where you spend your time."),
    WANDERER("The World Wanderer", "Your browsing reached websites from many different countries."),
    RENAISSANCE("The Renaissance Mind", "You moved across a wide variety of subjects."),
    DEEP("The Deep Thinker", "You prefer long, focused sessions on a subject."),
    NEWS("The News Observer", "You keep a regular eye on news and current affairs."),
    MINIMALIST("The Digital Minimalist", "A small set of favourite websites covers most of what you do."),
    TABBED("The Many-Tabbed Mind", "You regularly keep many tabs open at once."),
    ALL_ROUNDER("The All-Rounder", "Your interests are well balanced across the web."),
}

data class Personality(val primary: PersonalityType, val secondary: PersonalityType?, val evidence: List<String>, val scores: Map<PersonalityType, Double>)

object RecapEngine {
    const val MIN_PAGES_FOR_PERSONALITY = 25

    fun weekStartOf(date: LocalDate): LocalDate = date.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** The most recent Monday–Sunday week that has fully ended. Generated every Monday, as the previous week. */
    fun latestCompletedWeekStart(today: LocalDate): LocalDate = weekStartOf(today).minusWeeks(1)

    /** Hydrogen Annual is promoted from 1 December to 31 January; January belongs to the year that just ended. Null outside that period. */
    fun annualPeriodYear(today: LocalDate): Int? = when (today.monthValue) { 12 -> today.year; 1 -> today.year - 1; else -> null }

    fun statsFor(d: RecapData, from: LocalDate, to: LocalDate): PeriodStats {
        val inRange = d.days.entries.mapNotNull { (k, v) -> runCatching { LocalDate.parse(k) }.getOrNull()?.let { it to v } }
            .filter { !it.first.isBefore(from) && !it.first.isAfter(to) }
        val hostCount = HashMap<String, Int>(); val hostDays = HashMap<String, Int>(); val catCount = HashMap<String, Int>()
        val engines = HashMap<String, Int>(); val hours = HashMap<Int, Int>()
        var pages = 0; var sessions = 0; var ms = 0L; var searches = 0; var bookmarks = 0; var downloads = 0; var tabs = 0; var peak = 0
        var longest = 0L; var longN = 0; var night = 0; var morning = 0; var tabSum = 0
        for ((_, a) in inRange) {
            pages += a.pages; sessions += a.sessions; ms += a.ms; searches += a.searches; bookmarks += a.bookmarks
            downloads += a.downloads; tabs += a.tabsOpened; peak = maxOf(peak, a.peakTabs); longest = maxOf(longest, a.longestSessionMs)
            longN += a.longSessions; night += a.nightSessions; morning += a.morningSessions; tabSum += a.tabSum
            a.hosts.forEach { (h, n) -> hostCount.merge(h, n, Int::plus); hostDays.merge(h, 1, Int::plus) }
            a.categories.forEach { (c, n) -> catCount.merge(c, n, Int::plus) }
            a.engines.forEach { (e, n) -> engines.merge(e, n, Int::plus) }
            a.hours.forEach { (h, n) -> h.toIntOrNull()?.let { hours.merge(it, n, Int::plus) } }
        }
        fun top(m: Map<String, Int>, n: Int) = m.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(n).map { Ranked(it.key, it.value) }
        val newSites = d.firstSeen.filter { (_, day) -> runCatching { LocalDate.parse(day) }.getOrNull()?.let { !it.isBefore(from) && !it.isAfter(to) } == true }.keys.sorted()
        val newSet = newSites.toHashSet()
        val revisited = hostCount.keys.count { it !in newSet && d.firstSeen[it]?.let { fs -> runCatching { LocalDate.parse(fs) }.getOrNull()?.isBefore(from) } == true }
        val busiestDay = inRange.filter { it.second.pages > 0 }.maxWithOrNull(compareBy({ it.second.pages }, { it.first.toEpochDay() }))?.let { it.first to it.second.pages }
        val busiestHour = hours.entries.maxWithOrNull(compareBy({ it.value }, { -it.key }))?.let { it.key to it.value }
        val revisit = hostDays.entries.filter { it.value > 1 }.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { hostCount[it.key] }.thenBy { it.key }).firstOrNull()?.let { Ranked(it.key, it.value) }
        return PeriodStats(
            from, to, pages, sessions, ms, hostCount.size, inRange.count { it.second.pages > 0 }, busiestDay, busiestHour,
            top(hostCount, 10), top(catCount, 5), revisit, top(engines, 1).firstOrNull(), searches, bookmarks, downloads, tabs, peak,
            newSites, revisited, longest, longN, night, morning, if (sessions == 0) 0.0 else tabSum.toDouble() / sessions,
        )
    }

    fun compare(cur: PeriodStats, prev: PeriodStats): Comparison? {
        if (!prev.hasData) return null // never manufacture a comparison from missing history
        val changes = listOf(
            Change("Pages visited", cur.pages, prev.pages),
            Change("Websites visited", cur.uniqueSites, prev.uniqueSites),
            Change("New websites", cur.newSites.size, prev.newSites.size),
            Change("Browsing minutes", (cur.ms / 60_000).toInt(), (prev.ms / 60_000).toInt()),
            Change("Active days", cur.activeDays, prev.activeDays),
        )
        val c = cur.topSites.firstOrNull()?.name; val p = prev.topSites.firstOrNull()?.name
        return Comparison(changes, if (c != null && p != null) c != p else null, p)
    }

    fun weekly(d: RecapData, weekStart: LocalDate): WeeklyRecap {
        val end = weekStart.plusDays(6)
        val s = statsFor(d, weekStart, end)
        val prev = statsFor(d, weekStart.minusWeeks(1), weekStart.minusDays(1))
        return WeeklyRecap(weekStart, end, weekStart.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), weekStart.get(IsoFields.WEEK_BASED_YEAR), s, compare(s, prev), personalityFor(d, s))
    }

    /** Weeks (Monday dates) that have data and have ended before [today], newest first. */
    fun weeklyArchive(d: RecapData, today: LocalDate): List<WeeklyRecap> {
        val thisWeek = weekStartOf(today)
        return d.days.filter { it.value.pages > 0 }.keys.mapNotNull { runCatching { weekStartOf(LocalDate.parse(it)) }.getOrNull() }
            .distinct().filter { it.isBefore(thisWeek) }.sortedDescending().map { weekly(d, it) }
    }

    fun achievementsUnlockedIn(d: RecapData, from: LocalDate, to: LocalDate, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): List<String> =
        d.unlocked.filter { (_, t) -> val day = java.time.Instant.ofEpochMilli(t).atZone(zone).toLocalDate(); !day.isBefore(from) && !day.isAfter(to) }.keys.toList()

    fun annualYears(d: RecapData): List<Int> = d.days.filter { it.value.pages > 0 }.keys.mapNotNull { runCatching { LocalDate.parse(it).year }.getOrNull() }.distinct().sortedDescending()

    fun longestStreak(days: Collection<LocalDate>): Int {
        val sorted = days.distinct().sorted(); if (sorted.isEmpty()) return 0
        var best = 1; var run = 1
        for (i in 1 until sorted.size) { if (ChronoUnit.DAYS.between(sorted[i - 1], sorted[i]) == 1L) run++ else run = 1; best = maxOf(best, run) }
        return best
    }

    private fun entropy(counts: Collection<Int>): Double {
        val total = counts.sum().toDouble(); if (total <= 0 || counts.size < 2) return 0.0
        val h = -counts.filter { it > 0 }.sumOf { val p = it / total; p * ln(p) }
        return h / ln(counts.size.toDouble())
    }

    private fun period(h: Int) = when (h) { in 5..11 -> "Morning"; in 12..16 -> "Afternoon"; in 17..21 -> "Evening"; else -> "Night" }

    fun annual(d: RecapData, year: Int): AnnualRecap {
        val from = LocalDate.of(year, 1, 1); val to = LocalDate.of(year, 12, 31)
        val s = statsFor(d, from, to)
        val dayEntries = d.days.mapNotNull { (k, v) -> runCatching { LocalDate.parse(k) }.getOrNull()?.let { it to v } }.filter { it.first.year == year && it.second.pages > 0 }
        val byMonth = dayEntries.groupBy { it.first.monthValue }.mapValues { e -> e.value.sumOf { it.second.pages } }
        val byWeekday = dayEntries.groupBy { it.first.dayOfWeek }.mapValues { e -> e.value.sumOf { it.second.pages } }
        val periodPages = HashMap<String, Int>(); dayEntries.forEach { (_, a) -> a.hours.forEach { (h, n) -> h.toIntOrNull()?.let { periodPages.merge(period(it), n, Int::plus) } } }
        val interesting = s.newSites.map { it to dayEntries.sumOf { (_, a) -> a.hosts[it] ?: 0 } }.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first }).firstOrNull()?.let { Ranked(it.first, it.second) }
        val cats = s.topCategories
        val allCats = HashMap<String, Int>(); dayEntries.forEach { (_, a) -> a.categories.forEach { (c, n) -> allCats.merge(c, n, Int::plus) } }
        val countries = dayEntries.flatMap { it.second.hosts.keys }.distinct().mapNotNull { SiteCategories.countryOf(it) }.distinct().sorted()
        val prev = statsFor(d, LocalDate.of(year - 1, 1, 1), LocalDate.of(year - 1, 12, 31))
        val activeDays = s.activeDays
        val avgDaily = if (activeDays == 0) 0L else s.ms / activeDays
        val personality = personalityFor(d, s)
        val base = AnnualRecap(
            year, s, longestStreak(dayEntries.map { it.first }), avgDaily,
            byMonth.maxWithOrNull(compareBy({ it.value }, { -it.key }))?.let { it.key to it.value },
            byWeekday.maxWithOrNull(compareBy({ it.value }, { -it.key.value }))?.let { it.key to it.value },
            periodPages.maxByOrNull { it.value }?.key, interesting, allCats.size, entropy(allCats.values), countries,
            compare(s, prev), personality, emptyList(),
        )
        return base.copy(awards = awards(d, base))
    }

    /** Annual awards: regenerated for each year from that year's data only. An award with no supporting data is omitted. */
    fun awards(d: RecapData, a: AnnualRecap): List<Award> {
        val s = a.stats; if (!s.hasData) return emptyList()
        val out = ArrayList<Award>()
        s.topSites.firstOrNull()?.let { out += Award("destination", "Your Digital Destination", it.name, "Your most visited website", "${it.count} pages") }
        s.mostRevisited?.let { out += Award("returning", "The Place You Kept Returning To", it.name, "Seen on the most different days", "${it.count} days") }
        s.topCategories.firstOrNull()?.let { out += Award("world", "Your World This Year", it.name, "Your most explored category", "${it.count} pages") }
        a.interestingNewSite?.let { out += Award("discovery", "The Unexpected Discovery", it.name, "The new website you came back to most", "${it.count} pages") }
        s.busiestHour?.let { out += Award("hour", "The Hour That Was Yours", hourLabel(it.first), "Your most active hour", "${it.second} pages") }
        s.busiestDay?.let { out += Award("day", "Your Day on the Web", it.first.toString(), "Your most active day", "${it.second} pages") }
        if (s.longestSessionMs > 0) out += Award("rabbit", "The Rabbit Hole Award", durationLabel(s.longestSessionMs), "Your longest browsing session", durationLabel(s.longestSessionMs))
        mostDiverseMonth(d, a.year)?.let { out += Award("curious", "The Curious Mind Award", java.time.Month.of(it.first).name.lowercase().replaceFirstChar { c -> c.uppercase() }, "Your most diverse month", "${it.second} categories") }
        s.topEngine?.let { out += Award("answers", "The Search for Answers", it.name.replaceFirstChar { c -> c.uppercase() }, "Your most used search engine", "${it.count} searches") }
        a.personality?.let { out += Award("perspective", "The Year in Perspective", it.primary.title, it.primary.blurb, it.evidence.firstOrNull() ?: "") }
        return out
    }

    private fun mostDiverseMonth(d: RecapData, year: Int): Pair<Int, Int>? {
        val perMonth = HashMap<Int, Pair<MutableSet<String>, MutableSet<String>>>()
        d.days.forEach { (k, a) ->
            val date = runCatching { LocalDate.parse(k) }.getOrNull() ?: return@forEach
            if (date.year != year || a.pages == 0) return@forEach
            val p = perMonth.getOrPut(date.monthValue) { mutableSetOf<String>() to mutableSetOf() }
            p.first += a.categories.keys; p.second += a.hosts.keys
        }
        return perMonth.entries.maxWithOrNull(compareBy({ it.value.first.size }, { it.value.second.size }, { -it.key }))?.let { it.key to it.value.first.size }
    }

    fun hourLabel(h: Int): String { val n = h % 12; return "${if (n == 0) 12 else n}:00 ${if (h < 12) "AM" else "PM"}" }
    fun durationLabel(ms: Long): String { val m = ms / 60_000; return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min" }

    /** Personality from measurable patterns only. Returns null below [MIN_PAGES_FOR_PERSONALITY] pages: no guessing from thin data. */
    fun personalityFor(d: RecapData, s: PeriodStats): Personality? {
        if (s.pages < MIN_PAGES_FOR_PERSONALITY) return null
        val pages = s.pages.toDouble()
        val catShare = HashMap<String, Double>()
        // category shares from the whole period
        var catTotal = 0
        val catCounts = HashMap<String, Int>()
        d.days.forEach { (k, a) -> val dt = runCatching { LocalDate.parse(k) }.getOrNull() ?: return@forEach; if (!dt.isBefore(s.from) && !dt.isAfter(s.to)) a.categories.forEach { (c, n) -> catCounts.merge(c, n, Int::plus); catTotal += n } }
        catCounts.forEach { (c, n) -> catShare[c] = n.toDouble() / maxOf(1, catTotal) }
        val nonOther = catCounts.filterKeys { it != SiteCategories.OTHER }
        val hourly = HashMap<Int, Int>()
        d.days.forEach { (k, a) -> val dt = runCatching { LocalDate.parse(k) }.getOrNull() ?: return@forEach; if (!dt.isBefore(s.from) && !dt.isAfter(s.to)) a.hours.forEach { (h, n) -> h.toIntOrNull()?.let { hourly.merge(it, n, Int::plus) } } }
        val nightShare = hourly.filterKeys { RecapRecorder.isNight(it) }.values.sum() / pages
        val morningShare = hourly.filterKeys { RecapRecorder.isMorning(it) }.values.sum() / pages
        val newRatio = if (s.uniqueSites == 0) 0.0 else s.newSites.size.toDouble() / s.uniqueSites
        val top3 = s.topSites.take(3).sumOf { it.count } / pages
        val countries = d.days.filter { (k, _) -> runCatching { LocalDate.parse(k) }.getOrNull()?.let { !it.isBefore(s.from) && !it.isAfter(s.to) } == true }
            .flatMap { it.value.hosts.keys }.distinct().mapNotNull { SiteCategories.countryOf(it) }.distinct().size
        val longShare = if (s.sessions == 0) 0.0 else s.longSessions.toDouble() / s.sessions
        fun cap(x: Double) = x.coerceIn(0.0, 1.0)
        val ent = entropy(nonOther.values)
        val scores = linkedMapOf(
            PersonalityType.CURIOUS to cap(newRatio / 0.5),
            PersonalityType.KNOWLEDGE to cap(((catShare[SiteCategories.EDU] ?: 0.0) + (catShare[SiteCategories.REFERENCE] ?: 0.0)) / 0.35),
            PersonalityType.MIDNIGHT to cap(nightShare / 0.4),
            PersonalityType.FIRST_LIGHT to cap(morningShare / 0.55),
            PersonalityType.DIGITAL to cap((catShare[SiteCategories.TECH] ?: 0.0) / 0.3),
            PersonalityType.WANDERER to cap(countries / 8.0),
            PersonalityType.RENAISSANCE to if (nonOther.size >= 6) cap(ent / 0.85) else 0.0,
            PersonalityType.DEEP to cap(maxOf(longShare / 0.3, (s.avgSessionMs / 60_000.0) / 45.0)),
            PersonalityType.NEWS to cap((catShare[SiteCategories.NEWS] ?: 0.0) / 0.3),
            PersonalityType.MINIMALIST to if (s.uniqueSites <= 15) cap(top3 / 0.8) else 0.0,
            PersonalityType.TABBED to cap((s.avgTabsPerSession - 3) / 9.0),
        )
        val ranked = scores.entries.sortedByDescending { it.value }
        val best = ranked.first()
        val primary = if (best.value < 0.55) PersonalityType.ALL_ROUNDER else best.key
        val second = ranked.firstOrNull { it.key != primary && it.value >= 0.55 && it.value >= best.value * 0.75 }?.key
        val evidence = evidenceFor(primary, s, newRatio, nightShare, morningShare, catShare, countries, top3, longShare)
        return Personality(primary, second, evidence, scores)
    }

    private fun pct(x: Double) = "${(x * 100).roundToInt()}%"
    private fun evidenceFor(t: PersonalityType, s: PeriodStats, newRatio: Double, night: Double, morning: Double, cats: Map<String, Double>, countries: Int, top3: Double, longShare: Double): List<String> = when (t) {
        PersonalityType.CURIOUS -> listOf("${s.newSites.size} new websites", "${pct(newRatio)} of sites were new to you")
        PersonalityType.KNOWLEDGE -> listOf("${pct((cats[SiteCategories.EDU] ?: 0.0) + (cats[SiteCategories.REFERENCE] ?: 0.0))} of pages on learning and reference sites")
        PersonalityType.MIDNIGHT -> listOf("${pct(night)} of pages between 10 PM and 5 AM", "${s.nightSessions} night sessions")
        PersonalityType.FIRST_LIGHT -> listOf("${pct(morning)} of pages between 5 AM and noon", "${s.morningSessions} morning sessions")
        PersonalityType.DIGITAL -> listOf("${pct(cats[SiteCategories.TECH] ?: 0.0)} of pages on technology sites")
        PersonalityType.WANDERER -> listOf("$countries different country domains")
        PersonalityType.RENAISSANCE -> listOf("${s.topCategories.size}+ categories with a balanced spread")
        PersonalityType.DEEP -> listOf("${s.longSessions} sessions over 30 minutes", "Average session ${durationLabel(s.avgSessionMs)}")
        PersonalityType.NEWS -> listOf("${pct(cats[SiteCategories.NEWS] ?: 0.0)} of pages on news sites")
        PersonalityType.MINIMALIST -> listOf("${s.uniqueSites} websites in total", "Top three sites made up ${pct(top3)} of pages")
        PersonalityType.TABBED -> listOf("About ${"%.1f".format(s.avgTabsPerSession)} tabs open per session", "Peak of ${s.peakTabs} tabs")
        PersonalityType.ALL_ROUNDER -> listOf("No single pattern dominated", "${s.uniqueSites} websites across ${s.topCategories.size}+ categories")
    }
}
