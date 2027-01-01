package com.thebrowser.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel

private val BoostPresets = listOf(
    "Dark" to "html{filter:invert(.9) hue-rotate(180deg)} img,video{filter:invert(1) hue-rotate(180deg)}",
    "Sepia" to "html{filter:sepia(.45)}",
    "Grey" to "html{filter:grayscale(1)}",
    "Big text" to "body{zoom:1.15}",
    "Serif" to "body,p,li{font-family:Georgia,serif!important}",
)

@Composable
fun BoostDialog(vm: BrowserViewModel, host: String) {
    val state by vm.state.collectAsStateWithLifecycle()
    var css by remember(host) { mutableStateOf(state.settings.boosts[host].orEmpty()) }
    AlertDialog(onDismissRequest = { vm.boostHost = null }, title = { Text("Boost $host") },
        text = { Column {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BoostPresets.forEach { (name, rule) -> HChip(rule in css, { css = if (rule in css) css.replace(rule, "").trim() else (css + "\n" + rule).trim() }, { Text(name) }) }
            }
            OutlinedTextField(css, { css = it }, Modifier.fillMaxWidth().heightIn(max = 200.dp), label = { Text("Custom CSS") })
        } },
        confirmButton = { TextButton({ vm.saveBoost(host, css); vm.boostHost = null }) { Text("Save") } },
        dismissButton = { TextButton({ vm.saveBoost(host, ""); vm.boostHost = null }) { Text("Remove boost") } })
}

@Composable
fun SkillsDialog(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { vm.skillsOpen = false }, title = { Text("Your Skills") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            state.settings.skills.keys.forEach { k ->
                TextButton({ vm.updateSettings { it.copy(skills = it.skills - k) } }) { Text("Remove \"$k\"") }
            }
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
            OutlinedTextField(prompt, { prompt = it }, label = { Text("What should the AI do with the page?") })
        } },
        confirmButton = { TextButton({ vm.updateSettings { it.copy(skills = it.skills + (name.trim() to prompt.trim())) }; name = ""; prompt = "" }, enabled = name.isNotBlank() && prompt.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton({ vm.skillsOpen = false }) { Text("Done") } })
}
