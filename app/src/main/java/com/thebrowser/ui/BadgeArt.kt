package com.thebrowser.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thebrowser.core.recap.BadgeDef
import com.thebrowser.core.recap.Rarity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Rarity colours: Common neutral, Uncommon green, Rare silver-blue, Epic purple, Legendary gold. */
internal fun rarityColours(r: Rarity): Pair<Color, Color> = when (r) {
    Rarity.Common -> Color(0xFF8E8E93) to Color(0xFFD1D1D6)
    Rarity.Uncommon -> Color(0xFF1E9E55) to Color(0xFF7BE0A4)
    Rarity.Rare -> Color(0xFF3A7BD5) to Color(0xFFC9D6E8)
    Rarity.Epic -> Color(0xFF7B3FE4) to Color(0xFFD7B8FF)
    Rarity.Legendary -> Color(0xFFC8921A) to Color(0xFFFFE08A)
}

/** One distinct symbol per badge (each [BadgeDef.glyph] is unique), drawn inside a rarity-shaped medal. */
private val GLYPHS = mapOf(
    "wave" to "👋", "footsteps" to "👣", "face" to "🙂", "books" to "📚", "compass" to "🧭", "road" to "🛣️", "map" to "🗺️",
    "spark" to "✨", "question" to "❓", "stone" to "🪨", "trail" to "🥾", "gem" to "💎", "rainbow" to "🌈", "globe" to "🌍",
    "moon" to "🌙", "sunrise" to "🌅", "tabs" to "🗂️", "tabstack" to "📑", "bookmark" to "🔖", "vault" to "🏛️", "magnifier" to "🔎", "download" to "⬇️", "rabbit" to "🐇",
    "three" to "3️⃣", "week" to "📆", "month" to "🗓️", "sails" to "⛵", "chapters" to "📖",
    "page" to "📄", "twelve" to "🔁", "crown" to "👑", "anchor" to "⚓", "film" to "🎞️", "calendar" to "✅",
)

@Composable
fun BadgeArt(def: BadgeDef, unlocked: Boolean, size: Dp = 72.dp, modifier: Modifier = Modifier) {
    val (main, light) = rarityColours(def.rarity)
    val locked = Color(0xFF9A9AA0) to Color(0xFFE0E0E4)
    val (c1, c2) = if (unlocked) main to light else locked
    val sides = when (def.rarity) { Rarity.Common -> 0; Rarity.Uncommon -> 6; Rarity.Rare -> 8; Rarity.Epic -> 5; Rarity.Legendary -> 12 } // 0 = circle
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val brush = Brush.linearGradient(listOf(c2, c1), Offset.Zero, Offset(this.size.width, this.size.height))
            if (sides == 0) {
                drawCircle(brush, r * 0.96f, c); drawCircle(c1, r * 0.96f, c, style = Stroke(r * 0.06f)); drawCircle(Color.White.copy(alpha = 0.35f), r * 0.78f, c, style = Stroke(r * 0.03f))
            } else {
                val path = Path()
                for (i in 0 until sides) {
                    val a = (2 * PI * i / sides) - PI / 2
                    val p = Offset(c.x + (r * 0.96f * cos(a)).toFloat(), c.y + (r * 0.96f * sin(a)).toFloat())
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                path.close(); drawPath(path, brush); drawPath(path, c1, style = Stroke(r * 0.06f))
            }
        }
        Text(if (unlocked) (GLYPHS[def.glyph] ?: "★") else "🔒", fontSize = (size.value * 0.42f).sp)
    }
}
