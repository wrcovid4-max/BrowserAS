package com.thebrowser.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * Shared button styling for the whole app.
 *
 * These four functions have the same names and first parameters as Material 3's. Kotlin prefers a declaration in the SAME
 * package over one from a star import, so every file in com.thebrowser.ui that writes Button(...), OutlinedButton(...),
 * TextButton(...) or FilledTonalButton(...) gets Hydrogen's version automatically: 12dp corners, at least 44dp tall, and
 * 16dp side padding. Change a button's look here once instead of in every screen.
 */
private val ButtonPadding = PaddingValues(horizontal = HSpace.x4, vertical = HSpace.x2)

@Composable
fun Button(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = MaterialTheme.shapes.small,
    colors: ButtonColors = ButtonDefaults.buttonColors(), contentPadding: PaddingValues = ButtonPadding, content: @Composable RowScope.() -> Unit,
) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    androidx.compose.material3.Button(onClick, modifier.springPress(src).heightIn(min = HSize.button), enabled, shape, colors, contentPadding = contentPadding, interactionSource = src, content = content)
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = MaterialTheme.shapes.small,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(), contentPadding: PaddingValues = ButtonPadding, content: @Composable RowScope.() -> Unit,
) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    androidx.compose.material3.FilledTonalButton(onClick, modifier.springPress(src).heightIn(min = HSize.buttonMin), enabled, shape, colors, contentPadding = contentPadding, interactionSource = src, content = content)
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = MaterialTheme.shapes.small,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(), contentPadding: PaddingValues = ButtonPadding, content: @Composable RowScope.() -> Unit,
) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    androidx.compose.material3.OutlinedButton(
        onClick, modifier.springPress(src).heightIn(min = HSize.buttonMin), enabled, shape, colors,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), contentPadding = contentPadding, interactionSource = src, content = content,
    )
}

@Composable
fun TextButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = MaterialTheme.shapes.small,
    colors: ButtonColors = ButtonDefaults.textButtonColors(), contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding, content: @Composable RowScope.() -> Unit,
) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    androidx.compose.material3.TextButton(onClick, modifier.springPress(src).heightIn(min = HSize.touch), enabled, shape, colors, contentPadding = contentPadding, interactionSource = src, content = content)
}

/** Small caps-style label above a group of settings (12sp, +0.4 spacing). */
@Composable
fun HGroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier.padding(start = HSpace.x1, top = HSpace.x6, bottom = HSpace.x2), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A bordered 16dp container with 16dp padding. No shadow; use it only where grouping helps. */
@Composable
fun HCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) { Column(Modifier.padding(HSpace.x4), content = content) }
}

/** Title with a quieter second line, used by Spaces, Profiles and rules lists. */
@Composable
fun HTitleSubtitle(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}


/** The (i) button. Every description lives behind it: tap to read, nothing is printed under the setting. */
@Composable
fun InfoIcon(title: String, body: String, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = modifier.size(32.dp)) {
        Icon(Icons.Default.Info, contentDescription = "Information about $title", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
    )
}

/** A setting/feature label with its (i) button kept on the same horizontal line. */
@Composable
fun InfoNote(body: String, modifier: Modifier = Modifier, title: String = "About this") {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            modifier = Modifier.weight(1f).padding(end = HSpace.x2),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        InfoIcon(title, body)
    }
}

/** A heading with its (i) button on the same line. */
@Composable
fun TitleWithInfo(title: String, info: String, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleSmall) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = style)
        InfoIcon(title, info)
    }
}

/** A switch with its name and an (i) button; the description is inside the (i). */
@Composable
fun SettingSwitch(title: String, hint: String, checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(vertical = HSpace.x1), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).padding(end = HSpace.x1), style = MaterialTheme.typography.bodyLarge)
        InfoIcon(title, hint)
        Spacer(Modifier.width(HSpace.x1))
        androidx.compose.material3.Switch(checked, onCheckedChange, enabled = enabled)
    }
}

@Composable
fun SettingCard(title: String, info: String, content: @Composable ColumnScope.() -> Unit) {
    HCard {
        TitleWithInfo(title, info, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(HSpace.x2))
        content()
    }
}


/** A selectable chip whose chosen state is obvious in light and dark mode: filled with the accent colour and a check mark. */
@Composable
fun HChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    FilterChip(
        selected = selected, onClick = onClick, label = label, modifier = modifier.springPress(src, 0.93f), enabled = enabled, interactionSource = src,
        leadingIcon = if (selected) ({ Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }) else null,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}


/** The colour of the page-loading bar chosen in Settings → Appearance. Unspecified = the theme's own colour. */
val LocalProgressBarColor = androidx.compose.runtime.compositionLocalOf { androidx.compose.ui.graphics.Color.Unspecified }

/** Settings value ("default" or "#RRGGBB") → a colour, or Unspecified for the theme default. */
fun progressBarColorOf(setting: String): androidx.compose.ui.graphics.Color =
    com.thebrowser.core.util.CssColor.fromSetting(setting)?.let { androidx.compose.ui.graphics.Color(it) } ?: androidx.compose.ui.graphics.Color.Unspecified

/** Page-loading bar in Material 3 Expressive style: the wavy ("zig-zag") linear progress indicator. [progress] is 0f..1f. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PageLoadBar(progress: Float, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = LocalProgressBarColor.current) {
    if (color == androidx.compose.ui.graphics.Color.Unspecified) LinearWavyProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = modifier.fillMaxWidth())
    else LinearWavyProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = modifier.fillMaxWidth(), color = color)
}


/** A small live example of the chosen loading style, for Settings. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingStylePreview(style: String, color: androidx.compose.ui.graphics.Color, useAppIcon: Boolean = false) {
    if (style == "fill") Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val level by androidx.compose.animation.core.rememberInfiniteTransition(label = "fillPreview").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2600), androidx.compose.animation.core.RepeatMode.Reverse),
            label = "level",
        )
        LogoFill(level, 96.dp, useAppIcon = useAppIcon)
    } else if (style == "circle") Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (color == androidx.compose.ui.graphics.Color.Unspecified) CircularWavyProgressIndicator(progress = { 0.65f }, modifier = Modifier.size(96.dp))
        else CircularWavyProgressIndicator(progress = { 0.65f }, modifier = Modifier.size(96.dp), color = color)
    } else PageLoadBar(0.65f, color = color)
}
