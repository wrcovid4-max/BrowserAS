package com.thebrowser.core.features

import com.thebrowser.core.model.Bookmark
import com.thebrowser.core.model.BrowserState
import com.thebrowser.core.model.DEFAULT_PROFILE_ID
import com.thebrowser.core.model.Space
import com.thebrowser.core.state.AppJson
import kotlinx.serialization.Serializable

/**
 * The versioned, platform-neutral sync document that Hydrogen for Android, iOS and macOS are meant to share.
 * This repository only provides the Android side: there is no Mac companion or browser extension here, and nothing in this
 * file talks to a server. A document moves between devices through the file/folder the person already syncs (see Settings → Sync).
 */
object SharedSync {
    const val FORMAT = "hydrogen-sync"
    const val VERSION = 1

    @Serializable data class SBookmark(val id: String, val url: String, val title: String, val folder: String = "", val favourite: Boolean = false, val updated: Long, val deleted: Boolean = false)
    @Serializable data class SSpace(val id: String, val name: String, val colorArgb: Long, val emoji: String, val updated: Long, val deleted: Boolean = false)
    @Serializable data class SSetting(val value: String, val updated: Long)
    @Serializable data class Doc(
        val format: String = FORMAT, val version: Int = VERSION, val deviceId: String, val platform: String = "android", val generatedAt: Long,
        val bookmarks: List<SBookmark> = emptyList(), val spaces: List<SSpace> = emptyList(), val settings: Map<String, SSetting> = emptyMap(),
    )

    /** Remembers when each synced item last *changed* on this device, so a merge can tell newer from older. */
    @Serializable data class Ledger(val entries: Map<String, Entry> = emptyMap()) {
        @Serializable data class Entry(val hash: Int, val updated: Long)
        fun touch(key: String, content: String, now: Long): Pair<Ledger, Long> {
            val h = content.hashCode(); val e = entries[key]
            return if (e != null && e.hash == h) this to e.updated else copy(entries = entries + (key to Entry(h, now))) to now
        }
    }

    enum class ConflictKind { Bookmark, Space, Setting }
    data class Conflict(val kind: ConflictKind, val id: String, val winner: String, val reason: String)
    data class MergeResult(val doc: Doc, val conflicts: List<Conflict>, val duplicatesRemoved: Int)
    class Incompatible(message: String) : Exception(message)

    /** Settings that mean the same thing on every platform. Anything else is never written into the shared document. */
    val compatibleSettings = listOf("themeMode", "searchEngine", "defaultZoom", "trackingProtection", "blockPopups", "searchSuggestions", "searchBarPosition")

    fun parse(json: String): Doc {
        val d = runCatching { AppJson.decodeFromString(Doc.serializer(), json) }.getOrElse { throw Incompatible("This is not a Hydrogen sync file.") }
        if (d.format != FORMAT) throw Incompatible("This is not a Hydrogen sync file.")
        if (d.version > VERSION) throw Incompatible("This sync file is from a newer Hydrogen (format ${d.version}). Update Hydrogen to read it.")
        return d
    }
    fun toJson(d: Doc): String = AppJson.encodeToString(Doc.serializer(), d)

    fun normalUrl(u: String): String = u.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')

    private fun settingValues(s: com.thebrowser.core.model.Settings): Map<String, String> = mapOf(
        "themeMode" to s.themeMode, "searchEngine" to s.searchEngine, "defaultZoom" to s.defaultZoom.toString(),
        "trackingProtection" to s.trackingProtection.toString(), "blockPopups" to s.blockPopups.toString(),
        "searchSuggestions" to s.searchSuggestions.toString(), "searchBarPosition" to s.searchBarPosition,
    )

    /** Builds this device's document. Private Spaces (and their data) and everything not enabled in [FeatureSettings] stay out. */
    fun export(s: BrowserState, f: FeatureSettings, ledger: Ledger, deviceId: String, now: Long): Pair<Doc, Ledger> {
        var l = ledger
        val bms = if (!f.syncBookmarks) emptyList() else s.bookmarks.filter { it.profileId == DEFAULT_PROFILE_ID || s.profileIdOfSpace(s.activeSpaceId) == it.profileId }.map { b ->
            val (nl, t) = l.touch("b:${b.id}", "${b.url}|${b.title}|${b.folder}|${b.favourite}", now); l = nl
            SBookmark(b.id, b.url, b.title, b.folder, b.favourite, t)
        }
        val spaces = if (!f.syncSpaces) emptyList() else s.spaces.filter { PrivacyRules.spaceIsSyncable(f, it.id) }.map { sp ->
            val (nl, t) = l.touch("s:${sp.id}", "${sp.name}|${sp.colorArgb}|${sp.emoji}", now); l = nl
            SSpace(sp.id, sp.name, sp.colorArgb, sp.emoji, t)
        }
        val settings = if (!f.syncSettings) emptyMap() else settingValues(s.settings).mapValues { (k, v) ->
            val (nl, t) = l.touch("p:$k", v, now); l = nl; SSetting(v, t)
        }
        return Doc(deviceId = deviceId, generatedAt = now, bookmarks = bms, spaces = spaces, settings = settings) to l
    }

    private fun bmContent(b: SBookmark) = "${b.url}|${b.title}|${b.folder}|${b.favourite}|${b.deleted}"
    private fun spContent(s: SSpace) = "${s.name}|${s.colorArgb}|${s.emoji}|${s.deleted}"

    /** Newest change wins. Equal timestamps with different content are resolved by device id (stable on both sides) and reported. */
    fun merge(local: Doc, remote: Doc): MergeResult {
        val conflicts = ArrayList<Conflict>()
        fun <T> mergeById(a: List<T>, b: List<T>, id: (T) -> String, upd: (T) -> Long, same: (T, T) -> Boolean, kind: ConflictKind): List<T> {
            val out = LinkedHashMap<String, T>()
            a.forEach { out[id(it)] = it }
            for (r in b) {
                val l = out[id(r)]
                if (l == null) { out[id(r)] = r; continue }
                if (same(l, r)) continue
                val pick = when {
                    upd(r) > upd(l) -> r
                    upd(r) < upd(l) -> l
                    else -> if (remote.deviceId > local.deviceId) r else l
                }
                conflicts += Conflict(kind, id(r), if (pick === r) "remote" else "local", if (upd(r) == upd(l)) "same time, resolved by device order" else "newer change won")
                out[id(r)] = pick
            }
            return out.values.toList()
        }
        val b1 = mergeById(local.bookmarks, remote.bookmarks, { it.id }, { it.updated }, { x, y -> bmContent(x) == bmContent(y) }, ConflictKind.Bookmark)
        val s1 = mergeById(local.spaces, remote.spaces, { it.id }, { it.updated }, { x, y -> spContent(x) == spContent(y) }, ConflictKind.Space)
        val settings = LinkedHashMap(local.settings)
        for ((k, r) in remote.settings) {
            val l = settings[k]
            if (l == null) settings[k] = r
            else if (l.value != r.value) {
                val win = if (r.updated > l.updated || (r.updated == l.updated && remote.deviceId > local.deviceId)) r else l
                conflicts += Conflict(ConflictKind.Setting, k, if (win === r) "remote" else "local", if (r.updated == l.updated) "same time, resolved by device order" else "newer change won")
                settings[k] = win
            }
        }
        // duplicate prevention: the same URL in the same folder is one bookmark (newest kept)
        var removed = 0
        val seen = HashMap<String, SBookmark>()
        for (b in b1.sortedByDescending { it.updated }) {
            val key = normalUrl(b.url) + "|" + b.folder.lowercase()
            if (b.deleted) { seen.putIfAbsent("del:${b.id}", b); continue }
            if (seen.containsKey(key)) removed++ else seen[key] = b
        }
        val b2 = seen.values.sortedBy { it.title.lowercase() }
        return MergeResult(Doc(deviceId = local.deviceId, platform = local.platform, generatedAt = maxOf(local.generatedAt, remote.generatedAt), bookmarks = b2, spaces = s1, settings = settings), conflicts, removed)
    }

    /** Writes a merged document into local state. Deleted items are removed; nothing else on the device is touched. */
    fun apply(s: BrowserState, d: Doc, f: FeatureSettings): BrowserState {
        var out = s
        if (f.syncBookmarks) {
            val have = out.bookmarks.associateBy { normalUrl(it.url) + "|" + it.folder.lowercase() }.toMutableMap()
            val byId = out.bookmarks.associateBy { it.id }.toMutableMap()
            for (b in d.bookmarks) {
                if (b.deleted) { byId[b.id]?.let { byId.remove(it.id) }; continue }
                val key = normalUrl(b.url) + "|" + b.folder.lowercase()
                val existingById = byId[b.id]
                if (existingById != null) byId[b.id] = existingById.copy(url = b.url, title = b.title, folder = b.folder, favourite = b.favourite)
                else if (!have.containsKey(key)) { val nb = Bookmark(b.id, DEFAULT_PROFILE_ID, b.url, b.title, b.folder, b.favourite); byId[nb.id] = nb; have[key] = nb }
            }
            out = out.copy(bookmarks = byId.values.toList())
        }
        if (f.syncSpaces) {
            val sp = out.spaces.associateBy { it.id }.toMutableMap()
            for (r in d.spaces) {
                if (!PrivacyRules.spaceIsSyncable(f, r.id)) continue
                if (r.deleted) { if (sp.size > 1) sp.remove(r.id); continue }
                val cur = sp[r.id]
                sp[r.id] = cur?.copy(name = r.name, colorArgb = r.colorArgb, emoji = r.emoji) ?: Space(r.id, r.name, r.colorArgb, r.emoji, DEFAULT_PROFILE_ID)
            }
            out = out.copy(spaces = sp.values.toList())
        }
        if (f.syncSettings) {
            var st = out.settings
            d.settings.forEach { (k, v) ->
                st = when (k) {
                    "themeMode" -> if (v.value in listOf("system", "light", "dark")) st.copy(themeMode = v.value) else st
                    "searchEngine" -> st.copy(searchEngine = v.value)
                    "defaultZoom" -> v.value.toIntOrNull()?.takeIf { it in 50..300 }?.let { st.copy(defaultZoom = it) } ?: st
                    "trackingProtection" -> st.copy(trackingProtection = v.value.toBooleanStrictOrNull() ?: st.trackingProtection)
                    "blockPopups" -> st.copy(blockPopups = v.value.toBooleanStrictOrNull() ?: st.blockPopups)
                    "searchSuggestions" -> st.copy(searchSuggestions = v.value.toBooleanStrictOrNull() ?: st.searchSuggestions)
                    "searchBarPosition" -> if (v.value in listOf("top", "bottom")) st.copy(searchBarPosition = v.value) else st
                    else -> st // unknown keys from newer platforms are ignored, never guessed
                }
            }
            out = out.copy(settings = st)
        }
        return out
    }
}
