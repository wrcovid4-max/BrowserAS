package com.thebrowser.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.VpnAutoConnect

@Composable
fun AutoVpnCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    val context = LocalContext.current
    SettingCard("Auto VPN", "Turns on your VPN when you open Hydrogen. For your own VPN server, import its file into the WireGuard or OpenVPN for Android app, then enter its name here. Other VPN apps can only be opened; turn on their own auto-connect for the rest.") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
            listOf("off" to "Off", "wireguard" to "WireGuard", "openvpn" to "OpenVPN", "app" to "Other VPN app").forEach { (id, label) ->
                HChip(f.vpnMode == id, {
                    vm.updateFeatures { it.copy(vpnMode = id) }
                    if (id == "wireguard") vm.runtimePermissionLauncher?.invoke(arrayOf(VpnAutoConnect.WIREGUARD_PERMISSION)) { ok ->
                        if (!ok) vm.message = "Without that permission Hydrogen can't control WireGuard."
                    }
                }, { Text(label) })
            }
        }
        if (f.vpnMode == "wireguard" || f.vpnMode == "openvpn") {
            OutlinedTextField(f.vpnName, { v -> vm.updateFeatures { it.copy(vpnName = v) } }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(if (f.vpnMode == "wireguard") "Tunnel name" else "Profile name") })
        }
        if (f.vpnMode == "wireguard") Text("In WireGuard, also turn on Settings → Allow remote control apps.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (f.vpnMode == "app") {
            val apps = remember { VpnAutoConnect.vpnApps(context) }
            var open by remember { mutableStateOf(false) }
            Box {
                OutlinedButton({ open = true }, enabled = apps.isNotEmpty()) { Text(apps.firstOrNull { it.first == f.vpnApp }?.second ?: if (apps.isEmpty()) "No VPN apps installed" else "Choose app") }
                DropdownMenu(open, { open = false }) {
                    apps.forEach { (pkg, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { open = false; vm.updateFeatures { it.copy(vpnApp = pkg) } }) }
                }
            }
        }
        if (f.vpnMode != "off") OutlinedButton({
            vm.message = if (VpnAutoConnect.isActive(context)) "A VPN is already on." else VpnAutoConnect.connect(context, f.vpnMode, f.vpnName, f.vpnApp, byUser = true) ?: "Asked your VPN app to connect."
        }) { Text("Connect now") }
    }
}
