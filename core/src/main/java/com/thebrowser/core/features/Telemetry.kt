package com.thebrowser.core.features

import kotlinx.serialization.Serializable

/**
 * Phase 1 of telemetry: opt-in, counted on the device, never sent (there is no server yet).
 * Only fixed words and numbers can be stored: no addresses, searches, page text or identifiers.
 */
@Serializable
data class TelemetryData(
    val enabled: Set<String> = emptySet(),                          // categories the person switched on
    val counts: Map<String, Map<String, Int>> = emptyMap(),         // category → event → times
)

object Telemetry {
    val categories = listOf(
        Triple("crash", "Crash reports", "The type of error and where in Hydrogen's own code it happened. Never the error message."),
        Triple("usage", "Feature use", "How often menu commands are used."),
        Triple("performance", "Performance", "How long pages take to load, in rough groups."),
    )
    private val safe = Regex("[^A-Za-z_.&$ :-]")

    fun setEnabled(d: TelemetryData, category: String, on: Boolean): TelemetryData =
        if (on) d.copy(enabled = d.enabled + category)
        else d.copy(enabled = d.enabled - category, counts = d.counts - category) // switching off also deletes it

    fun record(d: TelemetryData, category: String, event: String): TelemetryData {
        if (category !in d.enabled) return d
        val name = event.replace(safe, "").trim().take(160)
        val map = d.counts[category].orEmpty()
        if (name.isEmpty() || (name !in map && map.size >= 200)) return d
        return d.copy(counts = d.counts + (category to map + (name to (map[name] ?: 0) + 1)))
    }

    fun loadBucket(ms: Long) = when { ms < 1000 -> "under one second"; ms < 3000 -> "one to three seconds"; ms < 10_000 -> "three to ten seconds"; else -> "over ten seconds" }

    /** From a crash report keeps only the exception class and Hydrogen's own frames (class.method). */
    fun crashSignature(report: String): String {
        val type = Regex("(?m)^([A-Za-z_][\\w.$]*(?:Exception|Error))\\b").find(report)?.groupValues?.get(1) ?: return ""
        val frame = Regex("at (com\\.thebrowser\\.[\\w.$]+)\\(").find(report)?.groupValues?.get(1)
        return type.substringAfterLast('.') + (frame?.let { " at " + it.removePrefix("com.thebrowser.") } ?: "")
    }
}
