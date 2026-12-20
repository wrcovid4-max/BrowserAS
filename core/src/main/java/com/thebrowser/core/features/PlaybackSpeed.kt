package com.thebrowser.core.features

/** One list of playback speeds for the Mini Player and every supported media surface. */
object PlaybackSpeed {
    val options = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
    fun label(s: Float) = if (s == s.toInt().toFloat()) "${s.toInt()}×" else "${s.toString().trimEnd('0')}×"
    fun next(current: Float): Float = options.firstOrNull { it > current + 0.001f } ?: options.first()
    fun clamp(s: Float): Float = options.minByOrNull { kotlin.math.abs(it - s) } ?: 1f
    /** JavaScript that applies the speed to every <video>/<audio> on the page. */
    fun js(speed: Float) = "document.querySelectorAll('video,audio').forEach(function(m){m.playbackRate=${clamp(speed)};m.defaultPlaybackRate=${clamp(speed)};});"
}

/** Reader mode font and layout choices. Night is a true-black theme; Mono uses the platform monospace. */
object ReaderStyle {
    val themes = listOf("light", "sepia", "dark", "night")
    fun nextTheme(t: String) = themes[(themes.indexOf(t).coerceAtLeast(0) + 1) % themes.size]
    fun fontCss(font: String) = when (font) { "serif" -> "Georgia, 'Times New Roman', serif"; "mono" -> "ui-monospace, 'SF Mono', 'Roboto Mono', Menlo, monospace"; else -> "Georgia, serif" }
    fun justifyCss(justify: Boolean) = if (justify) "text-align:justify;hyphens:auto;-webkit-hyphens:auto;" else ""
    /** background, text colour for each reader theme (ARGB hex without alpha). */
    fun colours(theme: String): Pair<String, String> = when (theme) {
        "sepia" -> "#F4ECD8" to "#5B4636"; "dark" -> "#1C1C1E" to "#E5E5E7"; "night" -> "#000000" to "#B8B8BD"; else -> "#FFFFFF" to "#1C1C1E"
    }
}
