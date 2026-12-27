@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.thebrowser.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.model.ThemePresets
import com.thebrowser.core.model.ThemeSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The browser's backdrop: shows behind the sidebar, toolbar and start page (web pages keep their own background). */
@Composable
fun ThemedBackground(vm: BrowserViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsStateWithLifecycle()
    val t = state.settings.theme
    val ctx = LocalContext.current
    val base = MaterialTheme.colorScheme.background
    val image by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, t.imageUri, t.mode) {
        value = if (t.mode == "image" && t.imageUri != null) withContext(Dispatchers.IO) {
            runCatching {
                val u = Uri.parse(t.imageUri)
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
                var sample = 1; while (o.outWidth / sample > 1800 || o.outHeight / sample > 1800) sample *= 2
                ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }?.asImageBitmap()
            }.getOrNull()
        } else null
    }
    Box(modifier.background(base)) {
        when {
            t.useSpaceColour -> Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(state.activeSpace.colorArgb).copy(alpha = 0.35f), base))))
            t.mode == "color" -> Box(Modifier.matchParentSize().background(Color(t.colorArgb)))
            t.mode == "gradient" -> Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(Color(t.gradientA), Color(t.gradientB)))))
            t.mode == "image" -> image?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop); Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = t.imageDim))) }
        }
    }
}

/** Translucent panel colour so the backdrop shows through when a custom look is active. */
@Composable
fun panelColor(vm: BrowserViewModel): Color {
    val state by vm.state.collectAsStateWithLifecycle()
    val t = state.settings.theme
    val s = MaterialTheme.colorScheme.surface
    return if (t.applyToSidebar && (t.mode != "default" || t.useSpaceColour)) s.copy(alpha = 0.72f) else s
}

@Composable
private fun Swatch(c: Long, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val grey = Color(c).luminance().let { 0.55f + it * 0.35f } // keeps a little light and shade between swatches
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(if (enabled) Color(c) else Color(grey, grey, grey, 0.55f))
            .then(if (enabled) Modifier.springClickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) { if (selected) Text("✓", color = if (!enabled) Color.Gray else if (ThemePresets.isDark(c)) Color.White else Color.Black) }
}

@Composable
fun AppearanceSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val t = state.settings.theme
    val context = LocalContext.current
    fun set(f: (ThemeSettings) -> ThemeSettings) = vm.updateSettings { it.copy(theme = f(it.theme)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }; set { v -> v.copy(mode = "image", imageUri = it.toString()) } }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        item { SettingCard("Theme", "Choose whether Hydrogen follows the device appearance or stays light or dark. This affects Hydrogen's interface, not the websites you visit.") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                listOf("system", "light", "dark").forEach { mode -> HChip(state.settings.themeMode == mode, { vm.updateSettings { it.copy(themeMode = mode) } }, { Text(mode.replaceFirstChar(Char::uppercase)) }) }
            }
        } }
        item { SettingCard("Font", "Choose the font Hydrogen uses for its own menus, settings and tabs. It does not change the fonts on websites. Some fonts are downloaded by Google Play services the first time you pick them; until then the default font is shown.") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                HydrogenFonts.forEach { (id, label, family) -> HChip(t.fontFamily == id, { set { v -> v.copy(fontFamily = id) } }, { Text(label, fontFamily = family) }) }
            }
        } }
        item { SettingCard("Accent colour", "Choose the accent used for selected controls and highlights, or follow the active Space's colour.") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                HChip(t.accentArgb == 0L, { set { v -> v.copy(accentArgb = 0L) } }, { Text("Follow Space") })
                ThemePresets.accents.forEach { c -> Swatch(c, t.accentArgb == c) { set { v -> v.copy(accentArgb = c) } } }
            }
        } }
        item { SettingCard("Wallpaper colours", "Material You can derive Hydrogen's accent from the Android wallpaper on supported devices. Turn it off to use the accent colour selected below.") {
            SettingSwitch("Use my wallpaper colours", "Hydrogen takes its colours from your phone's wallpaper.", state.settings.dynamicColor, { v -> vm.updateSettings { it.copy(dynamicColor = v) } })
        } }
        item { SettingCard("Background", "Choose a neutral background, a solid colour, a gradient or a picture for Hydrogen's own surfaces.") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                listOf("default" to "Default", "color" to "Colour", "gradient" to "Gradient", "image" to "Picture").forEach { (id, label) -> HChip(t.mode == id, { set { v -> v.copy(mode = id) } }, { Text(label) }) }
            }
        } }
        if (t.mode == "color") item { SettingCard("Background colour", "Select a preset solid colour for Hydrogen's browser surfaces.") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) { ThemePresets.colours.forEach { c -> Swatch(c, t.colorArgb == c) { set { v -> v.copy(colorArgb = c) } } } }
        } }
        if (t.mode == "gradient") item { SettingCard("Background gradient", "Choose a two-colour gradient preset for the browser chrome.") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                ThemePresets.gradients.forEach { g -> Box(Modifier.size(56.dp, 34.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(Color(g.a), Color(g.b)))).springClickable { set { v -> v.copy(gradientA = g.a, gradientB = g.b) } }, contentAlignment = Alignment.Center) { if (t.gradientA == g.a && t.gradientB == g.b) Text("✓", color = Color.White) } }
            }
        } }
        if (t.mode == "image") item { SettingCard("Background picture", "The selected picture is stored locally on this device and is only read by Hydrogen. Use the dimming control to keep interface text legible.") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                OutlinedButton({ picker.launch(arrayOf("image/*")) }, Modifier.weight(1f)) { Text(if (t.imageUri == null) "Choose picture" else "Change picture") }
                if (t.imageUri != null) OutlinedButton({ set { v -> v.copy(mode = "default", imageUri = null) } }) { Text("Remove") }
            }
            Text("Dimming · ${(t.imageDim * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
            Slider(t.imageDim, { v -> set { theme -> theme.copy(imageDim = v) } }, valueRange = 0f..0.8f)
        } }
        item { SettingCard("Space colour tint", "Apply a subtle tint based on the active Space's colour to Hydrogen's background.") {
            SettingSwitch("Tint with my Space's colour", "Gives the browser a soft tint of the colour of the Space you are in.", t.useSpaceColour, { v -> set { theme -> theme.copy(useSpaceColour = v) } })
        } }
        item { SettingCard("Translucent sidebar", "Allow the selected background to show through the sidebar and related browser panels.") {
            SettingSwitch("Show my background behind the side panel", "Lets your chosen background show through the side panel.", t.applyToSidebar, { v -> set { theme -> theme.copy(applyToSidebar = v) } })
        } }
        item { SettingCard("App icon", "Pick the Hydrogen launcher icon on its own page, with a preview, before you apply it.") {
            AppIconLink(vm)
        } }
        item { OutlinedButton({ vm.updateSettings { it.copy(theme = ThemeSettings()) } }, Modifier.fillMaxWidth()) { Text("Reset appearance") } }
    }
}

/** Where things sit: the bar, the toolbar, the Home page and what shows while a page loads. */
@Composable
fun ToolbarHomeSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val t = state.settings.theme
    val context = LocalContext.current
    fun set(f: (ThemeSettings) -> ThemeSettings) = vm.updateSettings { it.copy(theme = f(it.theme)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }; set { v -> v.copy(mode = "image", imageUri = it.toString()) } }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        item { SettingCard("Search bar", "Choose where the address and search bar sits and how it looks. Bottom keeps it under your thumb. Compact is a floating oval with just the address and menu, plus the buttons you choose. Compact + page colour paints the oval in the colour of the website at the edge it sits against; that colour is read from the page on your device only.") {
            Text("Position", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                listOf("top" to "Top", "bottom" to "Bottom").forEach { (id, label) -> HChip(state.settings.searchBarPosition == id, { vm.updateSettings { it.copy(searchBarPosition = id) }; vm.refreshPageColor() }, { Text(label) }) }
            }
            Text("Style", Modifier.padding(top = HSpace.x2), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                listOf("standard" to "Standard", "compact" to "Compact", "compact_color" to "Compact + page colour").forEach { (id, label) ->
                    HChip(state.settings.searchBarStyle == id, { vm.updateSettings { it.copy(searchBarStyle = id) }; if (id == "compact_color") vm.refreshPageColor() }, { Text(label) })
                }
            }
            if (state.settings.searchBarStyle != "standard") {
                Text("Buttons beside the compact bar", Modifier.padding(top = HSpace.x2), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                    listOf("sidebar" to "Sidebar", "home" to "Home", "back" to "Back", "forward" to "Forward", "tabs" to "Tabs", "bookmark" to "Star").forEach { (id, label) ->
                        val on = id in state.settings.compactBarButtons
                        HChip(on, { vm.updateSettings { s -> s.copy(compactBarButtons = if (on) s.compactBarButtons - id else s.compactBarButtons + id) } }, { Text(label) })
                    }
                }
                Text("The menu (⋮) always stays inside the bar so nothing is out of reach.", Modifier.padding(top = HSpace.x1), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } }
        item { SettingCard("Toolbar buttons", "Choose which buttons appear at the top of the browser. Turning one off only hides the button; the feature is still in the menu. Back and forward, AI and the star only show on wide screens.") {
            val hidden = state.settings.toolbarHidden
            listOf("home" to "Home", "back_forward" to "Back and forward", "ai" to "AI button", "bookmark" to "Bookmark star", "speed" to "Wi-Fi speed").forEach { (id, label) ->
                SettingSwitch(label, "Show or hide the $label button in the toolbar.", id !in hidden, { on -> vm.updateSettings { it.copy(toolbarHidden = if (on) it.toolbarHidden - id else (it.toolbarHidden + id).distinct()) } })
            }
        } }
        appearanceExtraItems(vm, state.settings)
        item { SettingCard("Full screen while scrolling", "When this is on, the address bar, tabs and the status bar slide out of the way as you scroll down a page, so you see more of it. Scroll back up a little, or reach the top of the page, and they return. Swipe from the top edge of the screen to see the status bar for a moment.") {
            SettingSwitch("Hide everything while scrolling down", "Hides the toolbar, tabs and status bar while you scroll down. They come back when you scroll up.", state.settings.immersiveScroll, { v -> vm.updateSettings { it.copy(immersiveScroll = v) } })
        } }
        item { SettingCard("Address bar editing", "Tap the address bar once to select the whole address. Tap again to open a roomy multi-line editor that shows the full link, including everything after the question mark. It closes when you are done.") {
            SettingSwitch("Expand long links automatically", "Opens the multi-line editor by itself when you paste or type a long link or text.", state.settings.features.autoExpandAddressBar, { v -> vm.updateFeatures { it.copy(autoExpandAddressBar = v) } })
        } }
        item { SettingCard("Home page", "Choose what the Home page shows below the search box.") {
            SettingSwitch("Show recent pages on Home", "Shows your last few visited pages under the search box. You can also hide the list with the X beside the word Recent.", state.settings.showRecents, { v -> vm.updateSettings { it.copy(showRecents = v) } })
            Spacer(Modifier.height(HSpace.x2))
            Text("Number of recent pages", style = MaterialTheme.typography.bodyMedium)
            Text("${state.settings.recentPagesCount.coerceIn(1, 10)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Slider(
                value = state.settings.recentPagesCount.coerceIn(1, 10).toFloat(),
                onValueChange = { value -> vm.updateSettings { it.copy(recentPagesCount = value.toInt().coerceIn(1, 10)) } },
                valueRange = 1f..10f,
                steps = 8,
            )
        } }
        item { SettingCard("Home menu", "Choose what the three-dot menu shows on the Home page, and in what order.") {
            Button({ vm.manage = com.thebrowser.ManageSection.HomeMenu }) { Text("Customise Home menu") }
        } }
        item { SettingCard("Loading indicator", "How a page loading is shown, and its colour. Wavy bar sits at the top of the page. Circle draws a wavy circle around the logo and the fun fact on the loading screen (loads with no loading screen still use the bar). Fill logo shows a large, faint Hydrogen logo that fills like a liquid as the page loads: it starts 75% full on a fast connection, 50% on a medium one, 25% on a slow one and empty on a very slow one, based on Android's estimate of your speed. The preview below shows your choice.") {
            val current = state.settings.progressBarColor
            val circle = state.settings.progressStyle == "circle"
            Text("Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Chips that don't fit move to the next line instead of being squashed.
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                HChip(state.settings.progressStyle != "circle" && state.settings.progressStyle != "fill", { vm.updateSettings { it.copy(progressStyle = "bar") } }, { Text("Wavy bar") })
                HChip(circle, { vm.updateSettings { it.copy(progressStyle = "circle") } }, { Text("Circle") })
                HChip(state.settings.progressStyle == "fill", { vm.updateSettings { it.copy(progressStyle = "fill") } }, { Text("Fill logo") })
            }
            if (state.settings.progressStyle == "fill") {
                Text("Logo to fill", Modifier.padding(top = HSpace.x3), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                    HChip(!state.settings.fillUsesAppIcon, { vm.updateSettings { it.copy(fillUsesAppIcon = false) } }, { Text("Hydrogen logo") })
                    HChip(state.settings.fillUsesAppIcon, { vm.updateSettings { it.copy(fillUsesAppIcon = true) } }, { Text("My home screen icon") })
                }
            }
            // The liquid uses the logo's own colours, so there is nothing to pick.
            val colourOn = state.settings.progressStyle != "fill"
            Text(if (colourOn) "Colour" else "Colour (not used by Fill logo)", Modifier.padding(top = HSpace.x3), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (colourOn) 1f else 0.6f))
            val presets = listOf(0xFF0F7B76L, 0xFF1A73E8L, 0xFF6C5CE7L, 0xFF2E7D32L, 0xFFF57C00L, 0xFFD93025L, 0xFFE91E63L, 0xFFF9AB00L, 0xFF000000L, 0xFFFFFFFFL)
            fun hex(c: Long) = "#%06X".format(c and 0xFFFFFFL)
            // Two tidy rows of five instead of a row that scrolls off the edge.
            presets.chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(top = HSpace.x2), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { c -> Swatch(c, current.equals(hex(c), ignoreCase = true), colourOn) { vm.updateSettings { it.copy(progressBarColor = hex(c)) } } }
                }
            }
            var custom by remember(current) { mutableStateOf(if (current.startsWith("#")) current else "") }
            Row(Modifier.fillMaxWidth().padding(top = HSpace.x3), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                OutlinedTextField(custom, { custom = it.trim().take(7); if (Regex("^#[0-9A-Fa-f]{6}$").matches(custom)) vm.updateSettings { s -> s.copy(progressBarColor = custom.uppercase()) } },
                    Modifier.weight(1f), enabled = colourOn, singleLine = true, label = { Text("Custom (#RRGGBB)") }, isError = custom.isNotEmpty() && !Regex("^#[0-9A-Fa-f]{6}$").matches(custom))
                HChip(current == "default", { vm.updateSettings { it.copy(progressBarColor = "default") } }, { Text("Theme") }, enabled = colourOn)
            }
            Text("Preview", Modifier.padding(top = HSpace.x3, bottom = HSpace.x1), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LoadingStylePreview(state.settings.progressStyle, progressBarColorOf(current), state.settings.fillUsesAppIcon)
        } }
        item { SettingCard("Fun facts", "Shows a short \"Did you know?\" fact under the logo on the loading screen that appears while a page starts to load. Turn it off if you prefer just the logo.") {
            SettingSwitch("Show fun facts while loading", "A fun fact appears under the logo on the loading screen.", state.settings.funFacts, { v -> vm.updateSettings { it.copy(funFacts = v) } })
            SettingSwitch("Facts beyond tech", "Also show facts about nature, space, history and more, not only technology.", state.settings.funFactsAllTopics, { v -> vm.updateSettings { it.copy(funFactsAllTopics = v) } }, enabled = state.settings.funFacts)
        } }
    }
}

/** Look settings that apply to every website; shown at the top of Website appearance. */
internal fun androidx.compose.foundation.lazy.LazyListScope.allSitesItems(vm: BrowserViewModel, state: com.thebrowser.core.model.BrowserState) {
        item { SettingCard("Dark mode for websites", "Darkens websites that do not have a dark theme of their own, so they are easier on the eyes at night. Some pages can look odd. Turning it on or off reloads your open tabs.") {
            SettingSwitch("Force dark mode on websites", "Makes most websites dark. Pictures and videos are left alone. Your open tabs reload when you change this.", state.settings.forceDarkWeb, { v -> vm.updateSettings { it.copy(forceDarkWeb = v) }; vm.rebuildSessions() })
        } }
        item { SettingCard("Default page zoom", "Makes text bigger or smaller on every website, from 50% to 200%. It applies to open pages straight away. Pinch-zoom still works on top of it.") {
            var zoom by remember { mutableStateOf(state.settings.defaultZoom.toFloat()) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(zoom, { zoom = (it / 5f).toInt() * 5f }, Modifier.weight(1f), valueRange = 50f..200f, onValueChangeFinished = { vm.updateSettings { s -> s.copy(defaultZoom = zoom.toInt()) } })
                Text("${zoom.toInt()}%", Modifier.width(56.dp), style = MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
            Text("Sample text at this size", fontSize = (16f * zoom / 100f).sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton({ zoom = 100f; vm.updateSettings { s -> s.copy(defaultZoom = 100) } }, Modifier.padding(top = HSpace.x2)) { Text("Reset to 100%") }
        } }
}

/**
 * Text colour that stays readable on the browser backdrop. A dark custom colour, gradient or photo needs light text,
 * a light one needs dark text; with the default backdrop the normal theme colour is used.
 */
@Composable
fun onBackdropColor(vm: BrowserViewModel): Color {
    val state by vm.state.collectAsStateWithLifecycle()
    val t = state.settings.theme
    val normal = MaterialTheme.colorScheme.onBackground
    val dark = when (t.mode) {
        "color" -> Color(t.colorArgb).luminance() < 0.5f
        "gradient" -> (Color(t.gradientA).luminance() + Color(t.gradientB).luminance()) / 2f < 0.5f
        "image" -> true
        else -> return normal
    }
    return if (dark) Color(0xFFF2F4F6) else Color(0xFF12161A)
}
