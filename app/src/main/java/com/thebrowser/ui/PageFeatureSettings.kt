package com.thebrowser.ui

import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.R

@Composable
private fun SwitchLine(text: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = HSize.menuRow), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); Switch(checked, onChange)
    }

/** Settings → Appearance: app icon, tab layout, hover preview and memory, passkeys, and the sites where items are hidden. */
@Composable
fun TabsAndPageSettings(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
    Column(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        SettingCard("App icon", "Choose the Hydrogen launcher icon. The launcher may take a moment to refresh after switching.") { AppIconSettings(vm) }
        SettingCard("Tab layout", "Vertical tabs use the sidebar and support hiding tabs into a compact icon rail. Horizontal tabs use the top tab strip.") {
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                HChip(s.tabLayout == "vertical", { vm.setTabLayout("vertical") }, { Text("Vertical tabs") })
                HChip(s.tabLayout == "horizontal", { vm.setTabLayout("horizontal") }, { Text("Horizontal tabs") })
            }
        }
        SettingCard("Tab hover preview", "Show a tab preview when pointing with a mouse, trackpad or stylus. Touch-only devices do not have hover.") {
            SwitchLine("Preview on hover", s.tabHoverPreview) { v -> vm.updateSettings { it.copy(tabHoverPreview = v) } }
        }
        SettingCard("Tab memory information", "Android doesn't tell apps how much memory a whole tab uses. Hydrogen shows an estimate of the page's own memory and whether the tab is active or sleeping.") {
            SwitchLine("Show memory use in hover card", s.tabHoverMemory) { v -> vm.updateSettings { it.copy(tabHoverMemory = v) } }
        }
        SettingCard("Passkeys", "Passkeys let you sign in with your fingerprint or face instead of a password. They work in tabs you open after changing this setting.") {
            SwitchLine("Use passkeys on websites (not in private tabs)", s.passkeys) { v -> vm.updateSettings { it.copy(passkeys = v) } }
        }
        SettingCard("Hide distracting items", "On a page, use the three-dot menu → Hide Distracting Items. Hidden elements are remembered per website and are not applied in private tabs.") {
            Text("Saved hidden items", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.hiddenElements.values.all { it.isEmpty() }) Text("Nothing hidden yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            state.hiddenElements.filterValues { it.isNotEmpty() }.forEach { (host, list) ->
                HCard { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("$host · ${list.size} hidden", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton({ vm.showHiddenItems(host) }) { Text("Show again") }
                } }
            }
        }
    }
}
/** Home-screen icons: the original white and black H, plus the 16 logo variations. Done by enabling exactly one launcher alias. */
@Composable
private fun AppIconSettings(vm: BrowserViewModel) {
    val ctx = LocalContext.current
    val pm = ctx.packageManager
    fun comp(name: String) = ComponentName(ctx.packageName, "com.thebrowser.$name")
    fun current(): String = ALL_ICON_ALIASES.firstOrNull { pm.getComponentEnabledSetting(comp(it)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED } ?: "IconWhite"
    var selected by remember { mutableStateOf(current()) }
    fun choose(alias: String) {
        runCatching {
            // Enable the new icon first so there is never a moment with no launcher entry.
            pm.setComponentEnabledSetting(comp(alias), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            ALL_ICON_ALIASES.filter { it != alias }.forEach { pm.setComponentEnabledSetting(comp(it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP) }
            selected = alias
            vm.message = "Icon changed. Your launcher can take a few seconds to update."
        }.onFailure { vm.message = "Couldn't change the icon on this device." }
    }
    Column(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
        Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x3)) {
            IconChoice("White", R.drawable.ic_launcher_fg_white, Color.White, selected == "IconWhite", Modifier.weight(1f)) { choose("IconWhite") }
            IconChoice("Black", R.drawable.ic_launcher_fg_black, Color.Black, selected == "IconBlack", Modifier.weight(1f)) { choose("IconBlack") }
        }
        NEW_APP_ICONS.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x3)) {
                row.forEach { ic -> IconChoice(ic.label, ic.preview, Color.Transparent, selected == ic.alias, Modifier.weight(1f)) { choose(ic.alias) } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun IconChoice(label: String, fg: Int, bg: Color, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, modifier = modifier, shape = RoundedCornerShape(HRadius.card), color = cs.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant),
    ) {
        Column(Modifier.padding(vertical = HSpace.x4), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(bg).then(if (bg == Color.White) Modifier else Modifier)) {
                Image(painterResource(fg), null, Modifier.fillMaxSize())
            }
            Text(label, style = if (selected) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium)
        }
    }
}
