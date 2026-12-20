package com.thebrowser.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File

/** What a line of a share card is about, so the person can hide a whole kind before anything leaves the app. */
enum class LineKind { Plain, Site, Stat, Category }
data class ShareLine(val text: String, val kind: LineKind = LineKind.Plain)
data class ShareCard(val kicker: String, val title: String, val lines: List<ShareLine>, val hue: Float)

internal fun ShareCard.visible(hideSites: Boolean, hideStats: Boolean, hideCategories: Boolean) =
    lines.filter { !(hideSites && it.kind == LineKind.Site) && !(hideStats && it.kind == LineKind.Stat) && !(hideCategories && it.kind == LineKind.Category) }

internal fun ShareCard.asText(hideSites: Boolean, hideStats: Boolean, hideCategories: Boolean): String =
    (listOf("$kicker — $title") + visible(hideSites, hideStats, hideCategories).map { it.text } + "Made with Hydrogen").joinToString("\n")

/** Draws the card as a 1080 × 1350 PNG with plain Canvas calls, so it works off-screen and in any theme. */
internal fun ShareCard.render(hideSites: Boolean, hideStats: Boolean, hideCategories: Boolean): Bitmap {
    val w = 1080; val h = 1350
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val top = android.graphics.Color.HSVToColor(floatArrayOf(hue % 360f, 0.65f, 0.7f)); val bottom = android.graphics.Color.HSVToColor(floatArrayOf((hue + 40) % 360f, 0.7f, 0.32f))
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP) })
    fun paint(size: Float, bold: Boolean, alpha: Int = 255) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; this.alpha = alpha; textSize = size; typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL) }
    fun wrap(text: String, p: Paint, maxW: Float): List<String> {
        val out = ArrayList<String>(); var line = ""
        for (word in text.split(' ')) { val t = if (line.isEmpty()) word else "$line $word"; if (p.measureText(t) <= maxW) line = t else { if (line.isNotEmpty()) out += line; line = word } }
        if (line.isNotEmpty()) out += line; return out
    }
    var y = 150f; val x = 90f; val maxW = w - 2 * x
    c.drawText(kicker.uppercase(), x, y, paint(34f, false, 210)); y += 90f
    val tp = paint(78f, true); wrap(title, tp, maxW).forEach { c.drawText(it, x, y, tp); y += 92f }
    y += 30f
    val lp = paint(46f, false)
    for (l in visible(hideSites, hideStats, hideCategories)) { for (part in wrap(l.text, lp, maxW)) { if (y > h - 170f) break; c.drawText(part, x, y, lp); y += 62f }; y += 14f }
    c.drawText("Hydrogen", x, h - 80f, paint(40f, true, 230))
    return bmp
}

internal fun shareText(ctx: Context, text: String) {
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }, "Share"))
}

/** Writes the PNG to the app's cache and hands it to Android's share sheet. Nothing is shared until the person picks an app. */
internal fun shareImage(ctx: Context, bmp: Bitmap) {
    val dir = File(ctx.cacheDir, "recap-share").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val f = File(dir, "hydrogen-recap-${System.currentTimeMillis()}.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, "Share"))
}

/** Preview + privacy switches + the three ways to share (PNG, text, copy). Never shares by itself. */
@Composable
fun ShareDialog(card: ShareCard, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var hideSites by remember { mutableStateOf(false) }; var hideStats by remember { mutableStateOf(false) }; var hideCats by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss, confirmButton = { TextButton(onDismiss) { Text("Close") } }, title = { Text("Share ${card.title}") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Choose what to leave out. Nothing is shared until you pick an app.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SettingSwitch("Hide website names", "Removes any line that names a website.", hideSites, { hideSites = it })
            SettingSwitch("Hide individual statistics", "Removes counts, times and dates.", hideStats, { hideStats = it })
            SettingSwitch("Hide browsing categories", "Removes category names.", hideCats, { hideCats = it })
            Text(card.asText(hideSites, hideStats, hideCats), Modifier.padding(vertical = 8.dp), fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button({ shareImage(ctx, card.render(hideSites, hideStats, hideCats)) }) { Text("Image") }
                OutlinedButton({ shareText(ctx, card.asText(hideSites, hideStats, hideCats)) }) { Text("Text") }
                OutlinedButton({ (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Hydrogen recap", card.asText(hideSites, hideStats, hideCats))) }) { Text("Copy") }
            }
        }
    })
}
