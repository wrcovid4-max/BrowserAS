package com.thebrowser.widgets

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thebrowser.MainActivity
import com.thebrowser.R
import com.thebrowser.core.atc.AirTrafficControl
import com.thebrowser.core.state.StateStore

/** Accent colours the person can pick for each widget (stored per widget on this device only). */
internal val ACCENTS = listOf("Violet" to 0xFF6C5CE7.toInt(), "Blue" to 0xFF1F9BE0.toInt(), "Green" to 0xFF1E9E55.toInt(), "Orange" to 0xFFF08A1C.toInt())
private fun prefs(c: Context) = c.getSharedPreferences("widget_accents", Context.MODE_PRIVATE)
internal fun accentOf(c: Context, id: Int) = prefs(c).getInt("w$id", ACCENTS[0].second)
internal fun setAccent(c: Context, id: Int, color: Int) = prefs(c).edit().putInt("w$id", color).apply()

private fun open(c: Context, code: Int, action: String): PendingIntent =
    PendingIntent.getActivity(c, code, Intent(c, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
private fun openUrl(c: Context, code: Int, url: String): PendingIntent =
    PendingIntent.getActivity(c, code, Intent(Intent.ACTION_VIEW, Uri.parse(url)).setClass(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

/** Android resizes widgets freely: show as many rows as the current height allows (about 38 dp each after the title). */
private fun rowsFor(o: Bundle?): Int = (((o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110) ?: 110) - 40) / 38).coerceIn(1, 6)

abstract class BaseWidget : AppWidgetProvider() {
    abstract fun build(c: Context, id: Int, options: Bundle?): RemoteViews
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { ids.forEach { m.updateAppWidget(it, build(c, it, m.getAppWidgetOptions(it))) } }
    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle) { m.updateAppWidget(id, build(c, id, o)) }   // resizing
    override fun onDeleted(c: Context, ids: IntArray) { prefs(c).edit().apply { ids.forEach { remove("w$it") } }.apply() }
}

class SearchWidget : BaseWidget() {
    override fun build(c: Context, id: Int, options: Bundle?) = RemoteViews(c.packageName, R.layout.widget_search).apply {
        setInt(R.id.accent, "setBackgroundColor", accentOf(c, id))
        setOnClickPendingIntent(R.id.root, open(c, id, MainActivity.ACTION_SEARCH))
    }
}

class QuickActionsWidget : BaseWidget() {
    override fun build(c: Context, id: Int, options: Bundle?) = RemoteViews(c.packageName, R.layout.widget_actions).apply {
        val items = listOf("New tab" to MainActivity.ACTION_NEW_TAB, "Private" to MainActivity.ACTION_NEW_PRIVATE_TAB, "Search" to MainActivity.ACTION_SEARCH, "Downloads" to MainActivity.ACTION_DOWNLOADS)
        val ids = intArrayOf(R.id.act0, R.id.act1, R.id.act2, R.id.act3)
        items.forEachIndexed { i, (label, action) -> setTextViewText(ids[i], label); setOnClickPendingIntent(ids[i], open(c, id * 10 + i, action)) }
    }
}

private fun listViews(c: Context, id: Int, options: Bundle?, title: String, rows: List<Pair<String, String>>, emptyText: String): RemoteViews =
    RemoteViews(c.packageName, R.layout.widget_list).apply {
        setInt(R.id.accent, "setBackgroundColor", accentOf(c, id))
        setTextViewText(R.id.title, title)
        val n = rowsFor(options)
        val rowIds = intArrayOf(R.id.row0, R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5)
        rowIds.forEachIndexed { i, rid ->
            val r = rows.getOrNull(i)
            if (r != null && i < n) { setViewVisibility(rid, android.view.View.VISIBLE); setTextViewText(rid, r.first); setOnClickPendingIntent(rid, openUrl(c, id * 10 + i, r.second)) } else setViewVisibility(rid, android.view.View.GONE)
        }
        setViewVisibility(R.id.empty, if (rows.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE); setTextViewText(R.id.empty, emptyText)
        setOnClickPendingIntent(R.id.title, open(c, id, MainActivity.ACTION_SEARCH))
    }

/** Favourite bookmarks first, then the newest. Private tabs are never bookmarked, so none can appear here. */
class BookmarksWidget : BaseWidget() {
    override fun build(c: Context, id: Int, options: Bundle?): RemoteViews {
        val bm = StateStore(c).loadState().bookmarks.sortedByDescending { it.favourite }.take(6).map { it.title.ifBlank { it.url } to it.url }
        return listViews(c, id, options, "Bookmarks", bm, "No bookmarks yet.")
    }
}

/** The sites in History you opened most. Empty when History is off or cleared; nothing is read from recaps or private tabs. */
class FrequentSitesWidget : BaseWidget() {
    override fun build(c: Context, id: Int, options: Bundle?): RemoteViews {
        val top = StateStore(c).loadState().history.mapNotNull { h -> AirTrafficControl.hostOf(h.url)?.removePrefix("www.") }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(6).map { it.key to "https://${it.key}" }
        return listViews(c, id, options, "Frequent sites", top, "Visit a few sites and they will show up here.")
    }
}

/** Shown when a widget is added: pick its accent colour. Light/dark appearance follows the phone. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(Activity.RESULT_CANCELED)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        setContent { MaterialTheme { Surface { Picker { color ->
            setAccent(this, id, color)
            val m = AppWidgetManager.getInstance(this)
            m.getAppWidgetInfo(id)?.provider?.let { p -> sendBroadcast(Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setComponent(p).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id))) }
            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)); finish()
        } } } }
    }
    @Composable private fun Picker(onPick: (Int) -> Unit) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Widget colour", style = MaterialTheme.typography.titleLarge)
            ACCENTS.forEach { (name, color) -> Button({ onPick(color) }, Modifier.fillMaxWidth()) { Text(name) } }
        }
    }
}
