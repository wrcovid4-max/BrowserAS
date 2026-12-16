package com.thebrowser.core.util

import com.thebrowser.core.model.Bookmark
import com.thebrowser.core.model.HistoryEntry
import com.thebrowser.core.vault.Credential
import com.thebrowser.core.vault.PasswordTools
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.io.ByteArrayInputStream
import java.util.UUID
import java.util.zip.ZipInputStream

/** What was found in the files the person picked. Nothing is stored until they confirm. */
data class BrowserImportResult(
    val bookmarks: List<Bookmark> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val passwords: List<Credential> = emptyList(),
    /** Plain-language notes: files that were not recognised, entries skipped. */
    val notes: List<String> = emptyList(),
) {
    val isEmpty get() = bookmarks.isEmpty() && history.isEmpty() && passwords.isEmpty()
    operator fun plus(o: BrowserImportResult) = BrowserImportResult(bookmarks + o.bookmarks, history + o.history, passwords + o.passwords, notes + o.notes)
}

/**
 * Reads what other browsers (Chrome, Safari, Arc, Dia, Firefox, Edge, Brave…) can export, by looking at what is inside a file
 * rather than at its name: Netscape bookmark HTML, Chromium "Bookmarks" JSON, Firefox bookmark backups, Google Takeout and
 * Safari history JSON, Arc's sidebar file, password CSV files, and ZIP files holding any of those.
 *
 * Best effort: browsers change their export formats. Anything not recognised is reported in [BrowserImportResult.notes], never guessed.
 */
object BrowserImport {
    private const val MAX_FILE = 64L * 1024 * 1024
    private const val MAX_TOTAL = 160L * 1024 * 1024
    private const val MAX_ENTRIES = 300
    private val json = Json { isLenient = true; ignoreUnknownKeys = true }

    fun parse(fileName: String, bytes: ByteArray, profileId: String): BrowserImportResult {
        if (bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) return parseZip(fileName, bytes, profileId)
        return parseText(fileName, bytes.toString(Charsets.UTF_8).trimStart('\uFEFF'), profileId)
    }

    private fun parseZip(zipName: String, bytes: ByteArray, profileId: String): BrowserImportResult {
        var out = BrowserImportResult()
        var total = 0L
        var entries = 0
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (e.isDirectory) continue
                    if (++entries > MAX_ENTRIES) { out += note("$zipName has more files than Hydrogen will read; the rest were skipped."); break }
                    val lower = e.name.lowercase()
                    if (!(lower.endsWith(".json") || lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".csv") || lower.endsWith(".txt"))) continue
                    val buf = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(16 * 1024)
                    var size = 0L
                    while (true) {
                        val n = z.read(chunk); if (n < 0) break
                        size += n; total += n
                        if (size > MAX_FILE || total > MAX_TOTAL) break
                        buf.write(chunk, 0, n)
                    }
                    if (size > MAX_FILE || total > MAX_TOTAL) { out += note("${e.name} is too large and was skipped."); if (total > MAX_TOTAL) break else continue }
                    out += parseText(e.name.substringAfterLast('/'), buf.toByteArray().toString(Charsets.UTF_8).trimStart('\uFEFF'), profileId, quietUnknown = true)
                }
            }
        }.onFailure { out += note("$zipName could not be opened as a ZIP file.") }
        if (out.isEmpty) out += note("Nothing Hydrogen recognises was found inside $zipName.")
        return out
    }

    private fun note(s: String) = BrowserImportResult(notes = listOf(s))

    internal fun parseText(name: String, text: String, profileId: String, quietUnknown: Boolean = false): BrowserImportResult {
        val t = text.trimStart()
        return when {
            t.isEmpty() -> note("$name is empty.")
            t.startsWith("<") && (t.contains("NETSCAPE-Bookmark", true) || t.contains("<DT>", true) || t.contains("<A HREF", true)) ->
                BrowserImportResult(bookmarks = BookmarksIO.import(text, profileId))
            t.startsWith("{") || t.startsWith("[") -> parseJson(name, t, profileId, quietUnknown)
            looksLikePasswordCsv(t) -> BrowserImportResult(passwords = PasswordTools.fromCsv(text))
            else -> if (quietUnknown) BrowserImportResult() else note("Hydrogen did not recognise $name.")
        }
    }

    private fun looksLikePasswordCsv(t: String): Boolean {
        val head = t.lineSequence().firstOrNull()?.lowercase().orEmpty()
        return head.contains("password") && (head.contains("url") || head.contains("uri") || head.contains("website") || head.contains("origin") || head.contains("hostname"))
    }

    // ---- JSON ----------------------------------------------------------------------------------------------------

    private fun parseJson(name: String, text: String, profileId: String, quiet: Boolean): BrowserImportResult {
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() ?: return if (quiet) BrowserImportResult() else note("$name is not valid JSON.")
        val bookmarks = mutableListOf<Bookmark>()
        val history = mutableListOf<HistoryEntry>()
        // Bookmark files have folders ("roots", "children") or Arc's "savedURL"; anything else with web addresses is history.
        val bookmarkShaped = text.contains("\"roots\"") || text.contains("\"children\"") || text.contains("\"savedURL\"")
        if (bookmarkShaped) walkBookmarks(root, "", profileId, bookmarks, topLevel = true) else walkHistory(root, profileId, history)
        val res = BrowserImportResult(bookmarks = bookmarks.distinctBy { it.folder + "\u0000" + it.url }, history = history.distinctBy { it.url + it.time })
        return if (res.isEmpty && !quiet) note("$name is JSON, but it holds no bookmarks or history Hydrogen knows how to read.") else res
    }

    private fun str(o: JsonObject, vararg keys: String): String? = keys.firstNotNullOfOrNull { k -> (o[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } }

    /**
     * Chromium (Chrome, Edge, Brave, Dia…) "Bookmarks" files: `roots` → folders with `children`, items with `type: "url"`.
     * Firefox backups: nodes with `uri` and `children`. Arc: any object that has `savedURL`.
     */
    private fun walkBookmarks(e: JsonElement, folder: String, pid: String, out: MutableList<Bookmark>, topLevel: Boolean = false) {
        when (e) {
            is JsonArray -> e.forEach { walkBookmarks(it, folder, pid, out) }
            is JsonObject -> {
                val url = str(e, "url", "uri", "savedURL")
                val title = str(e, "name", "title", "savedTitle").orEmpty()
                val children = e["children"] as? JsonArray
                if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                    out += Bookmark(UUID.randomUUID().toString(), pid, url, title.ifBlank { url }, folder)
                }
                if (children != null) {
                    val skipName = topLevel || title.isBlank() || title in setOf("Bookmarks bar", "Other bookmarks", "Mobile bookmarks", "bookmark_bar", "other", "synced")
                    val next = if (skipName) folder else if (folder.isBlank()) title else "$folder / $title"
                    children.forEach { walkBookmarks(it, next, pid, out) }
                }
                e.forEach { (k, v) -> if (k != "children" && (v is JsonObject || v is JsonArray)) walkBookmarks(v, if (k == "roots") "" else folder, pid, out) }
            }
            else -> {}
        }
    }

    /** Google Takeout `Browser History`, Safari's exported history, and Chrome's own history JSON. */
    private fun walkHistory(e: JsonElement, pid: String, out: MutableList<HistoryEntry>) {
        when (e) {
            is JsonArray -> e.forEach { walkHistory(it, pid, out) }
            is JsonObject -> {
                val url = str(e, "url", "destination_url", "URL", "uri")
                if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                    val time = timeOf(e)
                    out += HistoryEntry(UUID.randomUUID().toString(), pid, url, str(e, "title", "page_title", "name").orEmpty(), time)
                } else e.values.forEach { if (it is JsonObject || it is JsonArray) walkHistory(it, pid, out) }
            }
            else -> {}
        }
    }

    /** Milliseconds since 1970. Browsers use seconds, milliseconds, microseconds, or microseconds since 1601 (WebKit). */
    internal fun timeOf(o: JsonObject): Long {
        val raw = listOf("time_usec", "visit_time", "visitTime", "lastVisitTime", "lastVisitedDate", "last_visit_time", "time", "timestamp", "date")
            .firstNotNullOfOrNull { k -> (o[k] as? JsonPrimitive)?.doubleOrNull } ?: return System.currentTimeMillis()
        return toEpochMillis(raw)
    }

    internal fun toEpochMillis(v: Double): Long = when {
        v > 1.0e16 -> (v / 1000.0 - 11_644_473_600_000.0).toLong()   // WebKit/Chrome epoch, microseconds since 1601
        v > 1.0e14 -> (v / 1000.0).toLong()                          // microseconds since 1970
        v > 1.0e11 -> v.toLong()                                     // milliseconds
        v > 1.0e8 -> (v * 1000.0).toLong()                           // seconds
        else -> System.currentTimeMillis()                           // not a time we understand
    }
}
