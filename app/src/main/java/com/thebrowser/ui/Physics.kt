package com.thebrowser.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogProperties

/*
 * Spring physics for the whole app.
 *
 * Pressing squashes a control and letting go springs it back with a small overshoot, like pressing a real button.
 * Dialogs pop in on a spring. Only scale and transparency are animated (drawing, not layout), so nothing re-measures.
 *
 * Like the Button wrappers in HComponents.kt, IconButton and AlertDialog below have the same names as Material 3's, so every
 * screen in com.thebrowser.ui that writes IconButton(...) or AlertDialog(...) gets the springy version automatically.
 */

/** Squash while pressed, spring back with a little overshoot when released. */
fun Modifier.springPress(source: InteractionSource, pressedScale: Float = 0.9f): Modifier = composed {
    val down by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) pressedScale else 1f, spring(dampingRatio = 0.38f, stiffness = 500f), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Grow in from slightly smaller on a bouncy spring while fading in (dialogs, pop-ups). */
fun Modifier.springEnter(from: Float = 0.82f): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 380f)) }
    graphicsLayer {
        val v = a.value
        alpha = v.coerceIn(0f, 1f)
        val sc = from + (1f - from) * v
        scaleX = sc; scaleY = sc
    }
}

@Composable
fun IconButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(), interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val src = interactionSource ?: remember { MutableInteractionSource() }
    androidx.compose.material3.IconButton(onClick = onClick, modifier = modifier.springPress(src, 0.82f), enabled = enabled, colors = colors, interactionSource = src, content = content)
}

@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, modifier: Modifier = Modifier, dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null, title: @Composable (() -> Unit)? = null, text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape, containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor, titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor, tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest, confirmButton = confirmButton, modifier = modifier.springEnter(), dismissButton = dismissButton,
        icon = icon, title = title, text = text, shape = shape, containerColor = containerColor, iconContentColor = iconContentColor,
        titleContentColor = titleContentColor, textContentColor = textContentColor, tonalElevation = tonalElevation, properties = properties,
    )
}
