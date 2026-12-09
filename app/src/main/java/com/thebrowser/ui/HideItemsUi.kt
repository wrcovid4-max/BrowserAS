package com.thebrowser.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thebrowser.BrowserViewModel

/** Bottom bar shown while "Hide Distracting Items" is on: tap things on the page, then Hide, then Done. */
@Composable
fun HideItemsBar(vm: BrowserViewModel, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth().padding(8.dp), shape = MaterialTheme.shapes.extraLarge, tonalElevation = 6.dp, shadowElevation = 8.dp) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            Text(
                if (vm.hideSelected) "Selected. Tap Hide, or Larger to pick the whole block." else "Tap what you want to remove: pop-ups, banners, sign-in prompts…",
                fontSize = 13.sp, textAlign = TextAlign.Center,
            )
            val pad = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                OutlinedButton({ vm.hideLarger() }, Modifier.weight(1f), enabled = vm.hideSelected, contentPadding = pad) { Text("Larger", maxLines = 1, softWrap = false) }
                Button({ vm.hideSelectedItem() }, Modifier.weight(1f), enabled = vm.hideSelected, contentPadding = pad) { Text("Hide", maxLines = 1, softWrap = false) }
                OutlinedButton({ vm.hideUndo() }, Modifier.weight(1f), enabled = vm.hideCount > 0, contentPadding = pad) { Text("Undo", maxLines = 1, softWrap = false) }
                FilledTonalButton({ vm.endHideMode(true) }, Modifier.weight(1f), contentPadding = pad) { Text("Done", maxLines = 1, softWrap = false) }
            }
        }
    }
}
