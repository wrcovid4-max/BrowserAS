package com.thebrowser.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.AgentApprovalRequest
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.agent.AgentCatalog
import java.text.DateFormat
import java.util.Date

/** Always visible while an agent is acting: who, what, and a Stop button. Never hidden by the agent. */
@Composable
fun AgentBanner(vm: BrowserViewModel) {
    val a = vm.agents.activity ?: return
    Box(Modifier.fillMaxWidth().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Surface(Modifier.padding(top = 4.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.tertiaryContainer, tonalElevation = 6.dp) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🤖 ${a.name} is controlling this browser · ${a.lastTool.removePrefix("browser_")}", fontSize = 12.sp)
                TextButton({ vm.agents.stopAll() }) { Text("Stop", color = Color(0xFFB3261E)) }
            }
        }
    }
}

@Composable
fun AgentApprovalDialog(vm: BrowserViewModel, r: AgentApprovalRequest) {
    AlertDialog(
        onDismissRequest = { vm.agents.decide(false) },
        title = { Text("${r.agent} needs your approval") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(r.description, fontSize = 14.sp); r.host?.let { Text("Site: $it", fontSize = 12.sp) }; Text("Action: ${r.tool.removePrefix("browser_")}", fontSize = 12.sp); Text("Declines automatically after ${vm.state.value.settings.agent.approvalTimeoutSeconds} seconds.", fontSize = 11.sp) } },
        confirmButton = { TextButton({ vm.agents.decide(true) }) { Text("Approve") } },
        dismissButton = { TextButton({ vm.agents.decide(false) }) { Text("Decline") } },
    )
}

@Composable
fun AgentsSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val a = state.settings.agent
    val ctrl = vm.agents
    val context = LocalContext.current
    // Agents read and act on pages through scripts. Engines that cannot run page scripts (Firefox/Gecko) cannot do that, so those controls are greyed out.
    val engineOk = vm.engine.supportsContentScripts
    var pair by remember { mutableStateOf(false) }
    var blocked by remember(a.blockedDomains) { mutableStateOf(a.blockedDomains.joinToString(", ")) }
    var allowed by remember(a.allowedDomains) { mutableStateOf(a.allowedDomains.joinToString(", ")) }
    fun copy(t: String) { (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Hydrogen", t)); vm.message = "Copied." }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            if (!engineOk) InfoNote(title = "Not available with this engine", body = "The current rendering engine (Firefox) cannot run the page scripts that outside AI apps need to read and use pages, so these controls are greyed out. Switch to the Chromium engine in Settings → About to use them.")
            InfoNote(title = "Outside AI apps", body = "Let an outside AI app (Claude, ChatGPT, Muse or another compatible app) use this browser for you. It is off until you turn it on. It needs a code (called a token) that you create, it only works on this phone unless you allow your Wi-Fi, and every action is recorded below. These apps never see your passwords, can't use private tabs, and buying is blocked by default.")
            Row(verticalAlignment = Alignment.CenterVertically) { Text(if (ctrl.serverRunning) "On · http://127.0.0.1:${a.port}/mcp" else if (a.enabled) "On, but the port is busy" else "Off", Modifier.weight(1f), fontSize = 14.sp); Switch(a.enabled, { v -> ctrl.updateSettings { it.copy(enabled = v) } }, enabled = engineOk) }
            if (ctrl.paused) Row(verticalAlignment = Alignment.CenterVertically) { Text("Agent control is PAUSED", Modifier.weight(1f), color = Color(0xFFB3261E)); TextButton({ ctrl.resume() }) { Text("Resume") } }
            Button({ ctrl.stopAll() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E))) { Text("Stop all agents now") }
        }
        item { Text("Approvals", fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ask" to "Ask every action", "risky" to "Ask for risky actions", "auto" to "Auto (except payments, sending, deleting)").forEach { (id, l) -> FilterChip(a.mode == id, { ctrl.updateSettings { it.copy(mode = id) } }, { Text(l) }, enabled = engineOk) }
            }
            SettingSwitch("Let these apps see all my open tabs", "Normally they can only use their own separate tabs.", a.allowAllTabs, { v -> ctrl.updateSettings { it.copy(allowAllTabs = v) } }, engineOk)
            SettingSwitch("Let them reach buying steps", "You still have to approve each one.", a.allowPurchases, { v -> ctrl.updateSettings { it.copy(allowPurchases = v) } }, engineOk)
            SettingSwitch("Let other devices on my Wi-Fi connect", "Only turn this on at home or work. This connection is not encrypted.", a.allowLan, { v -> ctrl.updateSettings { it.copy(allowLan = v) } }, engineOk)
            OutlinedTextField(blocked, { blocked = it; ctrl.updateSettings { s -> s.copy(blockedDomains = it.split(',').map(String::trim).filter(String::isNotEmpty)) } }, Modifier.fillMaxWidth(), label = { Text("Sites these apps may never use (separate with commas, * is allowed)") }, singleLine = true, enabled = engineOk)
            AgentSlider(if (a.autoStopMinutes == 0) "Auto-pause: off" else "Auto-pause after ${a.autoStopMinutes} minutes of continuous control", "Pauses outside AI apps after this many minutes of non-stop control so nothing runs away. Set to 0 to turn it off.", a.autoStopMinutes, 0..60, engineOk) { v -> ctrl.updateSettings { it.copy(autoStopMinutes = v) } }
        }
        item { Text("Customize", fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                var portText by remember(a.port) { mutableStateOf(a.port.toString()) }
                val portOk = portText.toIntOrNull()?.let { it in 1024..65535 } == true
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(portText, { v -> portText = v.filter(Char::isDigit).take(5); portText.toIntOrNull()?.takeIf { it in 1024..65535 }?.let { pt -> ctrl.updateSettings { it.copy(port = pt) } } },
                        Modifier.weight(1f), label = { Text("Port (1024–65535)") }, singleLine = true, enabled = engineOk, isError = !portOk,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    InfoIcon("Port", "The number at the end of the address your AI app connects to. Change it only if another app already uses this one. Changing it restarts the connection, so apps must use the new address.")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(allowed, { allowed = it; ctrl.updateSettings { s -> s.copy(allowedDomains = it.split(',').map(String::trim).filter(String::isNotEmpty)) } }, Modifier.weight(1f),
                        label = { Text("Only these sites (empty = any site)") }, singleLine = true, enabled = engineOk)
                    InfoIcon("Only these sites", "If you fill this in, outside AI apps can only use these websites (separate with commas, * is allowed, for example *.wikipedia.org). The \"never use\" list above still wins.")
                }
                SettingSwitch("Keep the screen on while an app is working", "Stops the phone from locking in the middle of a task. It only applies while an outside AI app is controlling the browser.", a.keepScreenOn, { v -> ctrl.updateSettings { it.copy(keepScreenOn = v) } }, engineOk)
                AgentSlider("Approval waits ${a.approvalTimeoutSeconds} seconds", "How long a request for your approval stays on screen before it is declined for you. Declining is always the safe default.", a.approvalTimeoutSeconds, 15..300, engineOk) { v -> ctrl.updateSettings { it.copy(approvalTimeoutSeconds = v) } }
                AgentSlider("\"Controlling this browser\" banner stays ${a.bannerLingerSeconds} seconds", "How long the banner with the Stop button stays after an app's last action. The banner can't be turned off.", a.bannerLingerSeconds, 5..120, engineOk) { v -> ctrl.updateSettings { it.copy(bannerLingerSeconds = v) } }
                AgentSlider("Keep ${a.logLimit} activity-log entries", "How many recent actions the activity log below remembers.", a.logLimit, 50..1000, engineOk) { v -> ctrl.updateSettings { it.copy(logLimit = v) } }
                AgentSlider(if (a.defaultGrantDays == 0) "New codes: no expiry" else "New codes expire in ${a.defaultGrantDays} days", "The expiry that is already selected when you pair a new app. You can still change it each time.", a.defaultGrantDays, 0..90, engineOk) { v -> ctrl.updateSettings { it.copy(defaultGrantDays = v) } }
                Text("New codes start with", fontSize = 12.sp)
                ScopePresets(a.defaultScopes.toSet(), engineOk) { sc -> ctrl.updateSettings { it.copy(defaultScopes = sc.toList()) } }
            }
        }
        item { Text("Paired agents", fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        items(state.agentGrants, key = { it.id }) { g ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(g.name, fontSize = 15.sp); Text("${g.scopes.joinToString()} · ${if (g.expiresAt > 0) "expires ${DateFormat.getDateInstance().format(Date(g.expiresAt))}" else "no expiry"}${if (g.lastUsed > 0) " · last used ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(g.lastUsed))}" else ""}", fontSize = 11.sp) }
                TextButton({ ctrl.revoke(g.id) }) { Text("Revoke") }
            }
        }
        item { Button({ pair = true }, enabled = engineOk) { Text("Pair a new agent") } }
        item {
            Text("Connect", fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ copy("http://127.0.0.1:${a.port}/mcp") }, enabled = engineOk) { Text("Copy address") }
                OutlinedButton({ copy("Authorization: Bearer <your code>") }, enabled = engineOk) { Text("Copy header") }
                OutlinedButton({ copy("""{"mcpServers":{"hydrogen":{"command":"python3","args":["agent/hydrogen_mcp_bridge.py"],"env":{"HYDROGEN_URL":"http://127.0.0.1:${a.port}/mcp","HYDROGEN_TOKEN":"<your code>"}}}}""") }, enabled = engineOk) { Text("Copy Claude Desktop setup") }
            }
            InfoNote(title = "For advanced users", body = "For advanced users:\n• Apps that support MCP (a standard way for AI apps to use tools) over the web: use the address above and send the code in the header “Authorization: Bearer <token>”.\n• Claude Desktop (stdio): use agent/hydrogen_mcp_bridge.py with HYDROGEN_URL and HYDROGEN_TOKEN.\n• Phone to phone, or phone to computer, needs the Wi-Fi option above or your own secure tunnel. There is no cloud relay.")
        }
        item { Text("Activity log", fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        if (state.agentLog.isEmpty()) item { Text("No agent activity yet.", fontSize = 12.sp) }
        items(state.agentLog.take(60)) { e -> Text("${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(e.time))} · ${e.agent} · ${e.tool.removePrefix("browser_")}${if (e.host.isNotBlank()) " · ${e.host}" else ""} · ${e.outcome}", fontSize = 11.sp) }
    }
    if (pair) {
        var name by remember { mutableStateOf("") }; var scopes by remember { mutableStateOf(a.defaultScopes.filter { it in AgentCatalog.allScopes }.toSet().ifEmpty { setOf("read") }) }; var days by remember { mutableStateOf(a.defaultGrantDays.toFloat()) }
        AlertDialog(
            onDismissRequest = { pair = false }, title = { Text("Pair an agent") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Agent name (e.g. Claude)") }, singleLine = true)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Muse", "Claude Duet", "GPT Dots", "Claude", "ChatGPT").forEach { n -> FilterChip(name == n, { name = n }, { Text(n) }) }
                    }
                    ScopePresets(scopes, true) { scopes = it }
                    Text("What it may do", fontSize = 12.sp)
                    AgentCatalog.allScopes.forEach { s -> Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(s in scopes, { on -> scopes = if (on) scopes + s else scopes - s }); Text(when (s) { "read" -> "read: see pages and tabs"; "interact" -> "interact: click, type, scroll"; "navigate" -> "navigate: open URLs, back, reload"; else -> "tabs: open, switch, close" }, fontSize = 13.sp) } }
                    Text(if (days.toInt() == 0) "No expiry" else "Expires in ${days.toInt()} days", fontSize = 12.sp); Slider(days, { days = it }, valueRange = 0f..90f)
                }
            },
            confirmButton = { TextButton({ ctrl.lastNewToken = ctrl.createGrant(name, scopes.toList(), days.toInt()); pair = false }, enabled = scopes.isNotEmpty()) { Text("Create code") } },
            dismissButton = { TextButton({ pair = false }) { Text("Cancel") } },
        )
    }
    ctrl.lastNewToken?.let { tok ->
        AlertDialog(
            onDismissRequest = { ctrl.lastNewToken = null }, title = { Text("Copy this code now") },
            text = { Column { Text("It is shown only once and can't be shown again.", fontSize = 12.sp); Text(tok, fontSize = 12.sp, modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant).padding(6.dp)) } },
            confirmButton = { TextButton({ copy(tok) }) { Text("Copy code") } },
            dismissButton = { TextButton({ ctrl.lastNewToken = null }) { Text("Done") } },
        )
    }
}

@Composable
private fun AgentSlider(label: String, info: String, value: Int, range: IntRange, enabled: Boolean, onChange: (Int) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f), fontSize = 12.sp); InfoIcon(label, info) }
        Slider(value.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()), { onChange(it.toInt()) }, valueRange = range.first.toFloat()..range.last.toFloat(), enabled = enabled)
    }
}

/** One-tap permission sets for a new agent. The detailed checkboxes below stay available. */
@Composable
private fun ScopePresets(current: Set<String>, enabled: Boolean, onPick: (Set<String>) -> Unit) {
    val look = setOf("read"); val act = setOf("read", "interact", "navigate"); val all = AgentCatalog.allScopes.toSet()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(current == look, { onPick(look) }, { Text("Look only") }, enabled = enabled)
        FilterChip(current == act, { onPick(act) }, { Text("Look & act") }, enabled = enabled)
        FilterChip(current == all, { onPick(all) }, { Text("Everything") }, enabled = enabled)
    }
}
