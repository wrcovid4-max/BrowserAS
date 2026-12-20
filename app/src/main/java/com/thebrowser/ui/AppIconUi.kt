package com.thebrowser.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.ManageSection
import com.thebrowser.core.features.FeatureSettings
import com.thebrowser.core.features.IconLabels

private val TAGS = listOf("#E5484D", "#F08A1C", "#F5C400", "#1E9E55", "#1F9BE0", "#6C5CE7", "#D6409F", "#8E8E93")
private fun tagColour(hex: String?): Color? = hex?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }
private fun nameOf(f: FeatureSettings, e: IconEntry) = IconLabels.name(f, e.alias, e.label)

/** Settings → Appearance: a short row showing the icon in use, leading to the App Icon page. */
@Composable
fun AppIconLink(vm: BrowserViewModel) {
    val ctx = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val cur = remember(vm.manage) { currentAppIcon(ctx) }
    val e = ALL_ICON_ENTRIES.firstOrNull { it.alias == cur } ?: ALL_ICON_ENTRIES.first()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HSpace.x3)) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(e.plate)) { Image(painterResource(e.preview), null, Modifier.fillMaxSize()) }
        Column(Modifier.weight(1f)) { Text(nameOf(state.settings.features, e), style = MaterialTheme.typography.titleSmall); Text("Current icon", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Button({ vm.manage = ManageSection.AppIcon }) { Text("Change") }
    }
}

/** Settings → Appearance → App Icon: preview, a scrollable gallery, press-and-hold to rename or colour-tag, and an explicit Apply button. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIconScreen(vm: BrowserViewModel) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    var applied by remember { mutableStateOf(currentAppIcon(ctx)) }
    var picked by remember { mutableStateOf(applied) }
    var editing by remember { mutableStateOf<IconEntry?>(null) }
    val cols = if (LocalConfiguration.current.screenWidthDp >= 600) 5 else 3
    val pickedEntry = ALL_ICON_ENTRIES.first { it.alias == picked }
    val appliedEntry = ALL_ICON_ENTRIES.first { it.alias == applied }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ vm.manage = ManageSection.Appearance }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to Appearance") }
            Text("App Icon", style = MaterialTheme.typography.titleLarge)
        }
        LazyVerticalGrid(
            GridCells.Fixed(cols), Modifier.weight(1f).widthIn(max = 720.dp).align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(HSpace.x3), verticalArrangement = Arrangement.spacedBy(HSpace.x3), contentPadding = PaddingValues(bottom = HSpace.x4),
        ) {
            item(span = { GridItemSpan(cols) }) {
                HCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                        Box(Modifier.size(112.dp).clip(RoundedCornerShape(26.dp)).background(pickedEntry.plate)) { Image(painterResource(pickedEntry.preview), null, Modifier.fillMaxSize()) }
                        Text(nameOf(f, pickedEntry), style = MaterialTheme.typography.titleMedium)
                        Text(if (picked == applied) "This is your current icon" else "Preview. Currently in use: ${nameOf(f, appliedEntry)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
            item(span = { GridItemSpan(cols) }) { Text("Tap to preview. Press and hold to rename or colour-tag.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(ALL_ICON_ENTRIES, key = { it.alias }) { e ->
                val sel = e.alias == picked
                val tag = tagColour(f.iconColours[e.alias])
                val cs = MaterialTheme.colorScheme
                Surface(
                    Modifier.combinedClickable(onClick = { picked = e.alias }, onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); editing = e }),
                    shape = RoundedCornerShape(HRadius.card), color = cs.surface,
                    border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) cs.primary else (tag ?: cs.outlineVariant)),
                ) {
                    Column(Modifier.padding(vertical = HSpace.x3, horizontal = HSpace.x1), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(HSpace.x1)) {
                        Box { 
                            Box(Modifier.size(60.dp).clip(RoundedCornerShape(15.dp)).background(e.plate)) { Image(painterResource(e.preview), null, Modifier.fillMaxSize()) }
                            if (tag != null) Box(Modifier.align(Alignment.TopEnd).size(14.dp).background(tag, CircleShape).border(2.dp, cs.surface, CircleShape))
                            if (e.alias == applied) Box(Modifier.align(Alignment.BottomEnd).size(18.dp).background(cs.primary, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Default.Check, "In use", Modifier.size(12.dp), tint = cs.onPrimary) }
                        }
                        Text(nameOf(f, e), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = if (sel) cs.primary else cs.onSurface)
                    }
                }
            }
        }
        Surface(tonalElevation = 3.dp) {
            Column(Modifier.fillMaxWidth().widthIn(max = 720.dp).padding(HSpace.x4)) {
                Button(
                    { if (applyAppIcon(ctx, picked)) { applied = picked; vm.message = "Icon changed. Your launcher can take a few seconds to update." } else vm.message = "Couldn't change the icon on this device." },
                    Modifier.fillMaxWidth(), enabled = picked != applied,
                ) { Text(if (picked == applied) "In use" else "Apply “${nameOf(f, pickedEntry)}”") }
            }
        }
    }

    editing?.let { e ->
        var name by remember(e.alias) { mutableStateOf(f.iconNames[e.alias].orEmpty()) }
        var colour by remember(e.alias) { mutableStateOf(f.iconColours[e.alias]) }
        AlertDialog(
            onDismissRequest = { editing = null }, title = { Text("Rename “${e.label}”") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
                    OutlinedTextField(name, { name = it.take(24) }, label = { Text("Name") }, placeholder = { Text(e.label) }, singleLine = true)
                    Text("Colour tag", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x2), modifier = Modifier.horizontalScrollCompat2()) {
                        TAGS.forEach { hex -> Box(Modifier.size(34.dp).background(tagColour(hex)!!, CircleShape).border(if (colour == hex) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape).clip(CircleShape).combinedClickable(onClick = { colour = hex })) }
                        TextButton({ colour = null }) { Text("None") }
                    }
                    Text("Names and colours are for this gallery. Your phone's launcher always shows “Hydrogen”.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton({ vm.updateFeatures { IconLabels.recolour(IconLabels.rename(it, e.alias, name), e.alias, colour) }; editing = null }) { Text("Save") } },
            dismissButton = { Row { TextButton({ vm.updateFeatures { IconLabels.reset(it, e.alias) }; editing = null }) { Text("Reset") }; TextButton({ editing = null }) { Text("Cancel") } } },
        )
    }
}

@Composable private fun Modifier.horizontalScrollCompat2(): Modifier = this.then(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()))
