package com.thebrowser.core.feeds

import com.thebrowser.core.model.FeedItem
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

/** Reads RSS and Atom feeds. Anything that isn't a feed gives an empty list. */
object FeedParser {
    fun parse(input: InputStream): List<FeedItem> {
        val p = android.util.Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        p.setInput(input, null)
        val out = ArrayList<FeedItem>()
        var inItem = false
        var title = ""; var link = ""; var date = ""; var id = ""
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT && out.size < 100) {
            if (ev == XmlPullParser.START_TAG) {
                val n = p.name.lowercase()
                when {
                    n == "item" || n == "entry" -> { inItem = true; title = ""; link = ""; date = ""; id = "" }
                    inItem && n == "title" -> title = p.nextText().trim()
                    inItem && n == "link" -> {
                        val href = p.getAttributeValue(null, "href")
                        val rel = p.getAttributeValue(null, "rel")
                        val text = p.nextText().trim()
                        if (href != null) { if (link.isBlank() || rel == null || rel == "alternate") link = href } else if (text.isNotBlank()) link = text
                    }
                    inItem && (n == "pubdate" || n == "published" || n == "updated" || n == "dc:date") -> if (date.isBlank()) date = p.nextText().trim()
                    inItem && (n == "guid" || n == "id") -> id = p.nextText().trim()
                }
            } else if (ev == XmlPullParser.END_TAG && inItem && (p.name.equals("item", true) || p.name.equals("entry", true))) {
                if (link.startsWith("http")) out += FeedItem(id.ifBlank { link }, title.ifBlank { link }, link, parseTime(date))
                inItem = false
            }
            ev = p.next()
        }
        return out
    }

    private fun parseTime(s: String): Long {
        if (s.isBlank()) return System.currentTimeMillis()
        return runCatching { java.time.ZonedDateTime.parse(s, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()
            ?: System.currentTimeMillis()
    }
}
