package com.thebrowser.core.features

/** Android-side link handling preferences and the outgoing share text. */
object AppLinks {
    enum class Decision { Ask, OpenInApp, StayInBrowser }
    fun decision(pref: String): Decision = when (pref) { "open_in_app" -> Decision.OpenInApp; "stay_in_browser" -> Decision.StayInBrowser; else -> Decision.Ask }

    /** A per-site override of the global preference (host → pref). */
    fun effective(global: String, perHost: Map<String, String>, host: String): Decision = decision(perHost[host.lowercase().removePrefix("www.")] ?: global)

    fun shareText(title: String, url: String) = if (title.isBlank() || title == url) url else "$title\n$url"

    /** First http(s) link in text another app shared with Hydrogen (URL or text containing one). */
    fun firstLink(text: String?): String? = text?.let { Regex("https?://[^\\s<>\"']+").find(it)?.value?.trimEnd('.', ',', ')', ';') }
}
