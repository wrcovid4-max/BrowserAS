package com.thebrowser.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thebrowser.BrowserViewModel

/** Organize tabs by topic. Nothing changes until you press Apply, and the topic names can be edited. */
@Composable
fun OrganizeDialog(vm: BrowserViewModel, st: BrowserViewModel.OrganizeState) {
    val names = remember(st.proposals) { mutableStateListOf<String>().also { l -> st.proposals?.forEach { l.add(it.name) } } }
    val proposals = st.proposals
    AlertDialog(
        onDismissRequest = { vm.organize = null },
        title = { Text("Organize tabs by topic") },
        text = {
            if (proposals == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Put the ${st.candidates.size} tabs that aren't in a group into groups by topic, for example all your Travel tabs together.", fontSize = 14.sp)
                    InfoNote(title = "Two ways", body = "With AI: the page titles and website names of these tabs (not the page contents) are sent to the AI company you chose in Settings → AI, and it suggests the topics.\n\nOn this phone: simple word rules group the tabs and nothing is sent anywhere. It finds fewer topics.\n\nEither way you see the groups first and nothing changes until you press Apply.")
                    st.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    if (st.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            } else if (proposals.isEmpty()) {
                Text("No topics found. Try the other method, or open a few more tabs on the same subject.", fontSize = 14.sp)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(proposals.size) { i ->
                        Column {
                            OutlinedTextField(names.getOrElse(i) { proposals[i].name }, { v -> if (i < names.size) names[i] = v.take(24) }, singleLine = true, label = { Text("${proposals[i].tabIds.size} tabs") }, modifier = Modifier.fillMaxWidth())
                            proposals[i].tabIds.mapNotNull { id -> st.candidates.firstOrNull { it.id == id } }.forEach { t ->
                                Text("• " + t.displayTitle, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (proposals != null && proposals.isNotEmpty()) TextButton({ vm.applyTopics(proposals.mapIndexed { i, p -> p.copy(name = names.getOrElse(i) { p.name }.ifBlank { p.name }) }) }) { Text("Apply") }
            else if (proposals == null) TextButton({ vm.organizeWithAi() }, enabled = !st.busy) { Text("With AI") }
        },
        dismissButton = {
            Row {
                if (proposals == null) TextButton({ vm.organizeOnDevice() }, enabled = !st.busy) { Text("On this phone") }
                TextButton({ vm.organize = null }) { Text("Cancel") }
            }
        },
    )
}
