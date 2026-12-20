package com.thebrowser.core.features

import com.thebrowser.core.model.Bookmark
import com.thebrowser.core.model.Space
import com.thebrowser.core.util.BrowserImportResult

/** Preview and duplicate detection for imports, and the list of things "Clean up storage" may and may not remove. */
object ImportTools {
    data class Preview(val newBookmarks: List<Bookmark>, val duplicateBookmarks: List<Bookmark>, val folders: List<String>, val historyNew: Int, val historyDuplicates: Int, val passwords: Int, val notes: List<String>)

    private fun key(b: Bookmark) = SharedSync.normalUrl(b.url) + "|" + b.folder.lowercase()

    fun preview(r: BrowserImportResult, existing: List<Bookmark>, existingHistory: Set<Pair<String, Long>>): Preview {
        val have = existing.map { key(it) }.toHashSet()
        val newB = ArrayList<Bookmark>(); val dup = ArrayList<Bookmark>()
        for (b in r.bookmarks) if (have.add(key(b))) newB += b else dup += b
        val histNew = r.history.count { (it.url to it.time / 60_000) !in existingHistory }
        return Preview(newB, dup, r.bookmarks.map { it.folder }.filter { it.isNotBlank() }.distinct().sorted(), histNew, r.history.size - histNew, r.passwords.size, r.notes)
    }

    /** Spaces from an exported Space list: names already present are skipped, so importing twice never doubles them. */
    fun newSpaces(incoming: List<Space>, existing: List<Space>): List<Space> {
        val names = existing.map { it.name.lowercase() }.toHashSet()
        return incoming.filter { names.add(it.name.lowercase()) }
    }

    enum class Storage(val label: String, val safe: Boolean) {
        WebCache("Website cache", true), Thumbnails("Tab previews", true), OfflineArticles("Offline articles", true), DownloadsList("Downloads list", true),
        RecapData("Recap data", true), Cookies("Cookies and site data (signs you out of sites)", true),
        SavedPasswords("Saved passwords", false), Passkeys("Passkeys and login credentials", false),
    }
    /** Cleanup never includes passwords or login credentials, even if asked: those entries cannot be selected. */
    fun cleanable(): List<Storage> = Storage.values().filter { it.safe }
    fun sanitise(selected: Collection<Storage>): List<Storage> = selected.filter { it.safe }
}
