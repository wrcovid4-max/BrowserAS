package com.thebrowser.core.recap

import com.thebrowser.core.features.FeatureSettings
import java.time.LocalDate

/** Decides which recap notifications are due. Pure, so the background receiver and the app use the exact same rule. */
object RecapNotify {
    data class Due(val kind: String, val key: String, val text: String)

    const val WEEKLY_TEXT = "Your Hydrogen Weekly is ready. See what you explored this week."
    const val ANNUAL_TEXT = "Your Hydrogen Annual is here. Every visit tells a story."

    /** [notifiedWeek] / [notifiedYear] are the last ones already announced; a notice is never sent twice. */
    fun due(d: RecapData, f: FeatureSettings, today: LocalDate, notifiedWeek: String, notifiedYear: Int): List<Due> {
        if (!d.enabled) return emptyList()
        val out = ArrayList<Due>()
        val week = RecapEngine.latestCompletedWeekStart(today)
        if (f.recapNotifyWeekly && notifiedWeek != week.toString() && RecapEngine.statsFor(d, week, week.plusDays(6)).hasData) out += Due("weekly", week.toString(), WEEKLY_TEXT)
        val y = RecapEngine.annualPeriodYear(today)
        if (f.recapNotifyAnnual && y != null && notifiedYear != y && RecapEngine.statsFor(d, LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31)).hasData) out += Due("annual", y.toString(), ANNUAL_TEXT)
        return out
    }
}
