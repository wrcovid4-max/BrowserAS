package com.thebrowser.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.recap.RecapEngine
import com.thebrowser.core.recap.RecapTotals
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Hydrogen Recap: its own screen, outside Settings, for everything the browser counts about your browsing. */
@Composable
fun RecapCenter(vm: BrowserViewModel) {
    var tab by remember { mutableIntStateOf(if (vm.recapJump != null) 1 else 0) }
    LaunchedEffect(vm.recapJump) { if (vm.recapJump != null) tab = 1 }
    Dialog(onDismissRequest = { vm.manage = null }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = HSpace.x3, vertical = HSpace.x2), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ vm.manage = null }) { Icon(Icons.Default.Close, "Close") }
                    Text("Hydrogen Recap", style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("Overview") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Recaps & achievements") })
                }
                Box(Modifier.fillMaxSize().padding(horizontal = HSpace.x4, vertical = HSpace.x3)) {
                    if (tab == 0) RecapOverview(vm) else RecapSection(vm)
                }
            }
        }
    }
}

private val PERIODS = listOf("Today" to 1, "7 days" to 7, "30 days" to 30, "All time" to null)

@Composable
private fun RecapOverview(vm: BrowserViewModel) {
    val data = vm.recap
    var period by remember { mutableIntStateOf(PERIODS.lastIndex) }
    val today = remember { LocalDate.now() }
    val t = remember(data, period) { RecapTotals.of(data, today, PERIODS[period].second) }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                PERIODS.forEachIndexed { i, p -> HChip(period == i, { period = i }, { Text(p.first) }) }
            }
        }
        if (!data.enabled) item { Text("Counting is off. Turn on \"Browsing recaps\" under Recaps & achievements to start again.", color = MaterialTheme.colorScheme.error) }
        if (data.firstUse > 0) item {
            val since = Instant.ofEpochMilli(data.firstUse).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("d MMM yyyy"))
            Text("Counting since $since. Time is estimated from the pages you load. Private tabs are never counted.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val stats = listOf(
            "Time spent" to RecapEngine.durationLabel(t.ms), "Websites visited" to "%,d".format(t.sites.size),
            "Pages opened" to "%,d".format(t.pages), "Browsing sessions" to "%,d".format(t.sessions),
            "Longest session" to RecapEngine.durationLabel(t.longestSessionMs), "Days active" to "%,d".format(t.daysActive),
            "Searches" to "%,d".format(t.searches), "Tabs opened" to "%,d".format(t.tabsOpened),
            "Most tabs at once" to "%,d".format(t.peakTabs), "Bookmarks added" to "%,d".format(t.bookmarks),
            "Downloads" to "%,d".format(t.downloads),
        )
        items(stats.chunked(2)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                row.forEach { (label, value) ->
                    HCard(Modifier.weight(1f)) {
                        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        ranked("Categories", t.categories)
        ranked("Search engines", t.engines)
        ranked("Websites", t.sites)
        if (t.pages == 0) item { Text("Nothing recorded for this period yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.ranked(title: String, rows: List<Pair<String, Int>>) {
    if (rows.isEmpty()) return
    item { Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = HSpace.x3)) }
    items(rows) { (name, count) ->
        Row {
            Text(name, Modifier.weight(1f).padding(end = HSpace.x2), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("%,d".format(count), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
