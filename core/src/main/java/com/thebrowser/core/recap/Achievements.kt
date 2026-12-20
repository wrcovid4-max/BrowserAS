package com.thebrowser.core.recap

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class Rarity(val label: String) { Common("Common"), Uncommon("Uncommon"), Rare("Rare"), Epic("Epic"), Legendary("Legendary") }
enum class BadgeCategory(val label: String) {
    Milestones("Browsing milestones"), Discovery("Discovery"), Habits("Browsing habits"), Consistency("Consistency"), Annual("Annual")
}

/** [shape]/[glyph] pick the badge artwork in the UI (each badge has its own pairing; see BadgeArt). */
data class BadgeDef(
    val id: String, val name: String, val description: String, val category: BadgeCategory,
    val rarity: Rarity, val target: Long, val unit: String, val glyph: String,
)

data class BadgeStatus(val def: BadgeDef, val progress: Long, val unlockedAt: Long?) {
    val unlocked get() = unlockedAt != null
    val fraction: Float get() = if (def.target <= 0) 0f else (minOf(progress, def.target).toFloat() / def.target)
}

/** Every number a badge can depend on, derived from [RecapData]. Counts are real; nothing is estimated. */
data class AchievementContext(
    val pages: Long, val sessions: Long, val uniqueSites: Long, val categories: Long, val countries: Long,
    val nightSessions: Long, val morningSessions: Long, val peakTabs: Long, val bookmarks: Long, val searches: Long,
    val downloads: Long, val longSessions: Long, val bestStreak: Long, val activeDays: Long, val monthsInBestYear: Long,
    val bestNewInWeek: Long, val littleKnownRevisited: Long, val firstWeekOfYear: Long, val steadyYear: Long,
    val completedYear: Long, val daysSinceFirstUse: Long, val annualOpened: Long, val bestWeeklyOpenedInYear: Long,
)

object Achievements {
    private fun b(id: String, name: String, desc: String, cat: BadgeCategory, r: Rarity, target: Long, unit: String, glyph: String) =
        BadgeDef(id, name, desc, cat, r, target, unit, glyph)

    private val M = BadgeCategory.Milestones; private val D = BadgeCategory.Discovery
    private val H = BadgeCategory.Habits; private val C = BadgeCategory.Consistency; private val A = BadgeCategory.Annual

    val catalogue: List<BadgeDef> = listOf(
        b("hello_internet", "Hello, Internet!", "Visit your first website.", M, Rarity.Common, 1, "pages", "wave"),
        b("journey_begins", "The Journey Begins", "Visit 100 pages.", M, Rarity.Common, 100, "pages", "footsteps"),
        b("familiar_face", "A Familiar Face", "Visit 1,000 pages.", M, Rarity.Uncommon, 1_000, "pages", "face"),
        b("thousand_stories", "A Thousand Stories", "Visit 10,000 pages.", M, Rarity.Epic, 10_000, "pages", "books"),
        b("hundred_journeys", "100 Journeys", "Complete 100 browsing sessions.", M, Rarity.Uncommon, 100, "sessions", "compass"),
        b("long_journey", "The Long Journey", "Complete 500 browsing sessions.", M, Rarity.Rare, 500, "sessions", "road"),
        b("thousand_adventures", "A Thousand Adventures", "Complete 1,000 browsing sessions.", M, Rarity.Epic, 1_000, "sessions", "map"),

        b("one_more_thing", "Just One More Thing", "Visit 10 unique websites.", D, Rarity.Common, 10, "websites", "spark"),
        b("curious_one", "The Curious One", "Visit 50 unique websites.", D, Rarity.Uncommon, 50, "websites", "question"),
        b("no_stone", "No Stone Unturned", "Visit 100 unique websites.", D, Rarity.Rare, 100, "websites", "stone"),
        b("off_beaten_path", "Off the Beaten Path", "Discover 25 new domains in one week.", D, Rarity.Rare, 25, "new domains", "trail"),
        b("little_known", "A Little-Known Treasure", "Discover a lesser-known website and come back to it on another day.", D, Rarity.Uncommon, 1, "websites", "gem"),
        b("world_of_interests", "A World of Interests", "Explore 10 different website categories.", D, Rarity.Rare, 10, "categories", "rainbow"),
        b("world_homepage", "The World Is Your Homepage", "Visit websites from 20 identifiable country domains.", D, Rarity.Epic, 20, "countries", "globe"),

        b("after_dark", "After Dark", "Complete 50 sessions during nighttime hours.", H, Rarity.Rare, 50, "night sessions", "moon"),
        b("first_light", "First Light", "Complete 50 sessions during morning hours.", H, Rarity.Rare, 50, "morning sessions", "sunrise"),
        b("room_for_one", "Room for One More", "Reach 25 simultaneously open tabs.", H, Rarity.Uncommon, 25, "tabs", "tabs"),
        b("mind_full_tabs", "A Mind Full of Tabs", "Reach 50 simultaneously open tabs.", H, Rarity.Epic, 50, "tabs", "tabstack"),
        b("saved_later", "Saved for Later", "Save 50 bookmarks.", H, Rarity.Uncommon, 50, "bookmarks", "bookmark"),
        b("keeper_knowledge", "Keeper of Knowledge", "Save 200 bookmarks.", H, Rarity.Epic, 200, "bookmarks", "vault"),
        b("answer_seeker", "The Answer Seeker", "Perform 500 searches.", H, Rarity.Rare, 500, "searches", "magnifier"),
        b("worth_keeping", "Worth Keeping", "Complete 100 downloads.", H, Rarity.Rare, 100, "downloads", "download"),
        b("rabbit_hole", "Down the Rabbit Hole", "Complete 10 sessions exceeding 30 minutes.", H, Rarity.Uncommon, 10, "long sessions", "rabbit"),

        b("three_days", "Three Days, One Journey", "Browse on three consecutive days.", C, Rarity.Common, 3, "days", "three"),
        b("week_wonder", "A Week of Wonder", "Browse on seven consecutive days.", C, Rarity.Uncommon, 7, "days", "week"),
        b("here_all_month", "Here, All Month", "Browse on 30 consecutive days.", C, Rarity.Epic, 30, "days", "month"),
        b("always_exploring", "Always Exploring", "Browse on 100 different days.", C, Rarity.Rare, 100, "days", "sails"),
        b("every_chapter", "Every Chapter Counts", "Browse during all 12 months of a calendar year.", C, Rarity.Epic, 12, "months", "chapters"),

        b("new_chapter", "A New Chapter", "Browse during the first week of the year (1–7 January).", A, Rarity.Common, 1, "year starts", "page"),
        b("twelve_months", "Twelve Months, Endless Stories", "Browse on at least 10 days in every month of one calendar year.", A, Rarity.Legendary, 12, "steady months", "twelve"),
        b("year_was_yours", "The Year Was Yours", "Complete a full calendar year of browsing activity (every month of a year that has ended).", A, Rarity.Legendary, 1, "years", "crown"),
        b("from_beginning", "Here from the Beginning", "Use Hydrogen for 365 days.", A, Rarity.Legendary, 365, "days", "anchor"),
        b("remember_year", "Remember This Year", "Open Hydrogen Annual for the first time.", A, Rarity.Common, 1, "recaps", "film"),
        b("every_week", "Every Week Counts", "Open 40 weekly recaps in a calendar year.", A, Rarity.Epic, 40, "weekly recaps", "calendar"),
    )

    fun byId(id: String) = catalogue.firstOrNull { it.id == id }

    fun contextOf(d: RecapData, nowMs: Long, today: LocalDate): AchievementContext {
        val parsed = d.days.mapNotNull { (k, v) -> runCatching { LocalDate.parse(k) }.getOrNull()?.let { it to v } }
        val active = parsed.filter { it.second.pages > 0 }
        val activeDates = active.map { it.first }
        val cats = HashSet<String>(); active.forEach { cats += it.second.categories.keys }; cats.remove(SiteCategories.OTHER)
        val countries = d.firstSeen.keys.mapNotNull { SiteCategories.countryOf(it) }.toSet()
        val byYearMonths = activeDates.groupBy { it.year }.mapValues { e -> e.value.map { it.monthValue }.toSet() }
        val steady = activeDates.groupBy { it.year }.mapValues { e -> e.value.groupBy { it.monthValue }.count { m -> m.value.distinct().size >= 10 } }
        val completed = byYearMonths.count { (y, months) -> y < today.year && months.size == 12 }
        val newPerWeek = d.firstSeen.values.mapNotNull { runCatching { RecapEngine.weekStartOf(LocalDate.parse(it)) }.getOrNull() }.groupingBy { it }.eachCount()
        val littleKnown = active.flatMap { (_, a) -> a.hosts.keys }.groupingBy { it }.eachCount().filter { (h, days) -> days >= 2 && SiteCategories.isLittleKnown(h) }.size
        val firstWeek = activeDates.count { it.monthValue == 1 && it.dayOfMonth <= 7 }.coerceAtMost(1)
        val sinceFirst = if (d.firstUse <= 0L) 0L else ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(d.firstUse).atZone(java.time.ZoneId.systemDefault()).toLocalDate(), today)
        return AchievementContext(
            pages = active.sumOf { it.second.pages }.toLong(), sessions = active.sumOf { it.second.sessions }.toLong(),
            uniqueSites = d.firstSeen.size.toLong(), categories = cats.size.toLong(), countries = countries.size.toLong(),
            nightSessions = active.sumOf { it.second.nightSessions }.toLong(), morningSessions = active.sumOf { it.second.morningSessions }.toLong(),
            peakTabs = (active.maxOfOrNull { it.second.peakTabs } ?: 0).toLong(), bookmarks = parsed.sumOf { it.second.bookmarks }.toLong(),
            searches = parsed.sumOf { it.second.searches }.toLong(), downloads = parsed.sumOf { it.second.downloads }.toLong(),
            longSessions = parsed.sumOf { it.second.longSessions }.toLong(), bestStreak = RecapEngine.longestStreak(activeDates).toLong(),
            activeDays = activeDates.distinct().size.toLong(), monthsInBestYear = (byYearMonths.values.maxOfOrNull { it.size } ?: 0).toLong(),
            bestNewInWeek = (newPerWeek.values.maxOrNull() ?: 0).toLong(), littleKnownRevisited = littleKnown.toLong(), firstWeekOfYear = firstWeek.toLong(),
            steadyYear = (steady.values.maxOrNull() ?: 0).toLong(), completedYear = completed.toLong(), daysSinceFirstUse = sinceFirst,
            annualOpened = d.annualOpened.size.toLong(), bestWeeklyOpenedInYear = (d.weeklyOpened.values.maxOfOrNull { it.size } ?: 0).toLong(),
        )
    }

    fun progressOf(id: String, c: AchievementContext): Long = when (id) {
        "hello_internet", "journey_begins", "familiar_face", "thousand_stories" -> c.pages
        "hundred_journeys", "long_journey", "thousand_adventures" -> c.sessions
        "one_more_thing", "curious_one", "no_stone" -> c.uniqueSites
        "off_beaten_path" -> c.bestNewInWeek
        "little_known" -> c.littleKnownRevisited
        "world_of_interests" -> c.categories
        "world_homepage" -> c.countries
        "after_dark" -> c.nightSessions
        "first_light" -> c.morningSessions
        "room_for_one", "mind_full_tabs" -> c.peakTabs
        "saved_later", "keeper_knowledge" -> c.bookmarks
        "answer_seeker" -> c.searches
        "worth_keeping" -> c.downloads
        "rabbit_hole" -> c.longSessions
        "three_days", "week_wonder", "here_all_month" -> c.bestStreak
        "always_exploring" -> c.activeDays
        "every_chapter" -> c.monthsInBestYear
        "new_chapter" -> c.firstWeekOfYear
        "twelve_months" -> c.steadyYear
        "year_was_yours" -> c.completedYear
        "from_beginning" -> c.daysSinceFirstUse
        "remember_year" -> c.annualOpened
        "every_week" -> c.bestWeeklyOpenedInYear
        else -> 0
    }

    /** Statuses for every badge, locked or not. Progress is monotonic for unlocked badges (a unlocked badge stays unlocked and full). */
    fun statuses(d: RecapData, nowMs: Long, today: LocalDate): List<BadgeStatus> {
        val ctx = contextOf(d, nowMs, today)
        return catalogue.map { def ->
            val at = d.unlocked[def.id]
            BadgeStatus(def, if (at != null) maxOf(def.target, progressOf(def.id, ctx)) else progressOf(def.id, ctx), at)
        }
    }

    /** Unlocks every badge whose condition is now met and that is not unlocked yet. A badge is awarded once, ever. */
    fun unlockNew(d: RecapData, nowMs: Long, today: LocalDate): Pair<RecapData, List<BadgeDef>> {
        val ctx = contextOf(d, nowMs, today)
        val fresh = catalogue.filter { it.id !in d.unlocked && progressOf(it.id, ctx) >= it.target }
        if (fresh.isEmpty()) return d to emptyList()
        return d.copy(unlocked = d.unlocked + fresh.associate { it.id to nowMs }) to fresh
    }

    fun completion(statuses: List<BadgeStatus>): Int = if (statuses.isEmpty()) 0 else (statuses.count { it.unlocked } * 100) / statuses.size
}
