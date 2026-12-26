package com.thebrowser.core.features

/** A bookmark folder as plain text, so it can be sent through any app and added on another phone. */
object SharedFolder {
    const val HEADER = "HYDROGEN-FOLDER:"
    private const val MAX = 500

    fun encode(name: String, items: List<Pair<String, String>>): String = buildString {
        append(HEADER).append(clean(name)).append('\n')
        items.filter { web(it.second) }.take(MAX).forEach { (title, url) -> append(clean(title)).append('\t').append(url).append('\n') }
    }

    /** null unless the text is a shared folder with at least one web link. */
    fun parse(text: String): Pair<String, List<Pair<String, String>>>? {
        val lines = text.trim().lines()
        val first = lines.firstOrNull()?.takeIf { it.startsWith(HEADER) } ?: return null
        val name = clean(first.removePrefix(HEADER)).ifBlank { "Shared folder" }
        val items = lines.drop(1).mapNotNull { line ->
            val url = line.substringAfterLast('\t').trim()
            if (!web(url)) null else clean(line.substringBeforeLast('\t', "")).ifBlank { url } to url
        }.distinctBy { it.second }.take(MAX)
        return if (items.isEmpty()) null else name to items
    }

    private fun web(u: String) = (u.startsWith("https://") || u.startsWith("http://")) && u.none { it.isWhitespace() }
    private fun clean(s: String) = s.replace(Regex("[\\t\\r\\n]+"), " ").trim().take(200)
}
