package com.thebrowser.core.features

/** Custom Site Search Shortcuts: "yt cats" or (with double-tap-space) "yt␣␣" then a query. */
object SiteSearch {
    val defaults = listOf(
        SiteSearchShortcut("yt", "YouTube", "https://www.youtube.com/results?search_query=%s"),
        SiteSearchShortcut("w", "Wikipedia", "https://en.wikipedia.org/w/index.php?search=%s"),
        SiteSearchShortcut("gh", "GitHub", "https://github.com/search?q=%s"),
        SiteSearchShortcut("am", "Amazon", "https://www.amazon.com/s?k=%s"),
        SiteSearchShortcut("maps", "Google Maps", "https://www.google.com/maps/search/%s"),
    )

    fun valid(s: SiteSearchShortcut): Boolean =
        s.keyword.matches(Regex("[a-z0-9]{1,12}")) && s.urlTemplate.contains("%s") && (s.urlTemplate.startsWith("https://") || s.urlTemplate.startsWith("http://")) && s.name.isNotBlank()

    fun add(list: List<SiteSearchShortcut>, s: SiteSearchShortcut): List<SiteSearchShortcut> {
        val n = s.copy(keyword = s.keyword.trim().lowercase())
        return if (!valid(n)) list else list.filter { it.keyword != n.keyword } + n
    }

    private fun enc(q: String) = java.net.URLEncoder.encode(q.trim(), "UTF-8").replace("+", "%20")

    /** "yt cats and dogs" → the search URL; null when the first word is not a keyword or there is no query. */
    fun resolve(input: String, list: List<SiteSearchShortcut>): String? {
        val t = input.trimStart()
        val word = t.substringBefore(' ').lowercase()
        val rest = t.substringAfter(' ', "").trim()
        if (rest.isEmpty()) return null
        return list.firstOrNull { it.keyword == word }?.urlTemplate?.replace("%s", enc(rest))
    }

    /**
     * Double-tap-space: when the box holds just a keyword followed by two spaces (typed quickly), the keyword is "armed".
     * Returns the shortcut to arm and the cleaned text (keyword + single space), or null. Pass the full box text.
     */
    fun armOnDoubleSpace(text: String, list: List<SiteSearchShortcut>): Pair<SiteSearchShortcut, String>? {
        if (!text.endsWith("  ")) return null
        val word = text.trim().lowercase()
        if (word.contains(' ')) return null
        val s = list.firstOrNull { it.keyword == word } ?: return null
        return s to "${s.keyword} "
    }

    /** True when two space keystrokes arrived within [windowMs] (the input handler passes real event times). */
    fun isDoubleTap(previousSpaceAt: Long, nowAt: Long, windowMs: Long = 450) = previousSpaceAt > 0 && nowAt - previousSpaceAt in 0..windowMs
}
