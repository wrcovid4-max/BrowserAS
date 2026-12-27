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

/** Vertical or horizontal tabs. */
@Composable
fun TabLayoutCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
    SettingCard("Tab layout", "Vertical tabs use the sidebar and support hiding tabs into a compact icon rail. Horizontal tabs use the top tab strip.") {
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
            HChip(s.tabLayout == "vertical", { vm.setTabLayout("vertical") }, { Text("Vertical tabs") })
            HChip(s.tabLayout == "horizontal", { vm.setTabLayout("horizontal") }, { Text("Horizontal tabs") })
        }
    }
}

/** What appears when a pointer rests on a tab. */
@Composable
fun TabHoverCards(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
    Column(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        SettingCard("Tab hover preview", "Show a tab preview when pointing with a mouse, trackpad or stylus. Touch-only devices do not have hover.") {
            SwitchLine("Preview on hover", s.tabHoverPreview) { v -> vm.updateSettings { it.copy(tabHoverPreview = v) } }
        }
        SettingCard("Tab memory information", "Android doesn't tell apps how much memory a whole tab uses. Hydrogen shows an estimate of the page's own memory and whether the tab is active or sleeping.") {
            SwitchLine("Show memory use in hover card", s.tabHoverMemory) { v -> vm.updateSettings { it.copy(tabHoverMemory = v) } }
        }
    }
}

/** Passkeys, shown with Passwords. */
@Composable
fun PasskeysCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
    SettingCard("Passkeys", "Passkeys let you sign in with your fingerprint or face instead of a password. They work in tabs you open after changing this setting.") {
        SwitchLine("Use passkeys on websites (not in private tabs)", s.passkeys) { v -> vm.updateSettings { it.copy(passkeys = v) } }
    }
}

/** Sites where items were hidden. */
@Composable
fun HiddenItemsCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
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
