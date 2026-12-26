package com.thebrowser.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.TelemetryStore
import com.thebrowser.core.features.Telemetry
import com.thebrowser.core.features.TelemetryData

@Composable
fun TelemetryCard() {
    val context = LocalContext.current
    remember { TelemetryStore.load(context) }
    val data by TelemetryStore.data.collectAsStateWithLifecycle()
    var view by remember { mutableStateOf(false) }
    var policy by remember { mutableStateOf(false) }
    SettingCard("Telemetry", "All off unless you turn it on. Counts stay on this phone: nothing is sent, because there is no Hydrogen server yet.") {
        Telemetry.categories.forEach { (id, title, about) ->
            SettingSwitch(title, about, id in data.enabled, { on -> TelemetryStore.change(context) { Telemetry.setEnabled(it, id, on) } })
        }
        Text("Sending: not set up. Last sent: never.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
            OutlinedButton({ view = true }) { Text("View data") }
            OutlinedButton({ TelemetryStore.change(context) { TelemetryData(enabled = it.enabled) } }) { Text("Clear") }
        }
        TextButton({ policy = true }) { Text("Privacy policy") }
    }
    if (view) AlertDialog(onDismissRequest = { view = false }, title = { Text("Telemetry data") }, text = {
        Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
            if (data.counts.isEmpty()) Text("Nothing collected.")
            data.counts.forEach { (category, events) ->
                Text(Telemetry.categories.firstOrNull { it.first == category }?.second ?: category, style = MaterialTheme.typography.titleSmall)
                events.entries.sortedByDescending { it.value }.forEach { Text("${it.key}: ${it.value}", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }, confirmButton = { TextButton({ view = false }) { Text("Close") } })
    if (policy) AlertDialog(onDismissRequest = { policy = false }, title = { Text("Telemetry privacy") }, text = {
        Text("Telemetry is off until you switch a category on. It never records addresses, history, searches, passwords, cookies, page contents, an ID for you or your phone, or anything from private tabs. It is stored only on this phone. Switching a category off deletes what it collected. If sending is added later, you will be asked again first.")
    }, confirmButton = { TextButton({ policy = false }) { Text("Close") } })
}
