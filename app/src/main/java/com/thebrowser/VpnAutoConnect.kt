package com.thebrowser

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService

/**
 * Turns on a VPN when Hydrogen opens. Hydrogen has no VPN of its own: it tells the WireGuard or OpenVPN app to
 * connect a profile you imported there, or opens another VPN app you picked.
 */
object VpnAutoConnect {
    const val WIREGUARD = "com.wireguard.android"
    const val OPENVPN = "de.blinkt.openvpn"
    const val WIREGUARD_PERMISSION = "com.wireguard.android.permission.CONTROL_TUNNELS"
    private var openedOtherApp = false // only bring another app forward once per start, or you could never get back

    fun isActive(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        return cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
    }

    /** Installed apps that provide a VPN: package → name. */
    fun vpnApps(ctx: Context): List<Pair<String, String>> {
        val pm = ctx.packageManager
        return pm.queryIntentServices(Intent(VpnService.SERVICE_INTERFACE), 0)
            .map { it.serviceInfo.applicationInfo }.distinctBy { it.packageName }.filter { it.packageName != ctx.packageName }
            .map { it.packageName to pm.getApplicationLabel(it).toString() }.sortedBy { it.second.lowercase() }
    }

    /** Returns a message to show when it couldn't do what was asked. [byUser] is the "Connect now" button. */
    fun connect(ctx: Context, mode: String, name: String, app: String, byUser: Boolean = false): String? {
        if (mode == "off" || isActive(ctx)) return null
        return runCatching {
            when (mode) {
                "wireguard" -> {
                    if (ctx.checkSelfPermission(WIREGUARD_PERMISSION) != PackageManager.PERMISSION_GRANTED) "Allow Hydrogen to control WireGuard in Settings → Privacy → Auto VPN."
                    else if (name.isBlank()) "Enter your WireGuard tunnel name in Settings → Privacy → Auto VPN."
                    else { ctx.sendBroadcast(Intent("com.wireguard.android.action.SET_TUNNEL_UP").setPackage(WIREGUARD).putExtra("tunnel", name)); null }
                }
                "openvpn" -> {
                    if (name.isBlank()) "Enter your OpenVPN profile name in Settings → Privacy → Auto VPN."
                    else if (openedOtherApp && !byUser) null
                    else {
                        openedOtherApp = true
                        ctx.startActivity(Intent(Intent.ACTION_MAIN).setClassName(OPENVPN, "de.blinkt.openvpn.api.ConnectVPN")
                            .putExtra("de.blinkt.openvpn.api.profileName", name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); null
                    }
                }
                else -> {
                    val launch = ctx.packageManager.getLaunchIntentForPackage(app)
                    if (launch == null) "Choose a VPN app in Settings → Privacy → Auto VPN."
                    else if (openedOtherApp && !byUser) null
                    else { openedOtherApp = true; ctx.startActivity(launch); null }
                }
            }
        }.getOrElse { "Couldn't start the VPN app. Is it installed?" }
    }
}
