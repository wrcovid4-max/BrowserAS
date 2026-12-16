package com.thebrowser.core.util

/** Reads the colours websites report (theme-color meta tag, computed background) into ARGB ints. Returns null for anything it cannot read. */
object CssColor {
    fun parse(input: String): Int? {
        val s = input.trim().lowercase()
        if (s.isEmpty() || s == "transparent") return null
        if (s.startsWith("#")) {
            val h = s.drop(1)
            return when (h.length) {
                3 -> h.map { "$it$it" }.joinToString("").toIntOrNull(16)?.let { 0xFF000000.toInt() or it }
                6 -> h.toIntOrNull(16)?.let { 0xFF000000.toInt() or it }
                8 -> h.toLongOrNull(16)?.let { v -> (((v and 0xFF) shl 24) or (v ushr 8)).toInt() } // #rrggbbaa → argb
                else -> null
            }
        }
        if (s.startsWith("rgb")) {
            val nums = Regex("""[-+]?\d*\.?\d+%?""").findAll(s.substringAfter('(').substringBefore(')')).map { it.value }.toList()
            if (nums.size < 3) return null
            fun ch(v: String) = (if (v.endsWith("%")) v.dropLast(1).toDouble() * 2.55 else v.toDouble()).toInt().coerceIn(0, 255)
            val a = nums.getOrNull(3)?.let { if (it.endsWith("%")) it.dropLast(1).toDouble() / 100.0 else it.toDouble() } ?: 1.0
            if (a <= 0.05) return null // fully see-through: the page has no colour of its own here
            return (0xFF shl 24) or (ch(nums[0]) shl 16) or (ch(nums[1]) shl 8) or ch(nums[2])
        }
        return null
    }

    /** True when dark text is the readable choice on [argb]. */
    fun isLight(argb: Int): Boolean {
        val r = (argb shr 16) and 0xFF; val g = (argb shr 8) and 0xFF; val b = argb and 0xFF
        return (0.299 * r + 0.587 * g + 0.114 * b) > 150
    }

    /** "#RRGGBB" (what the colour setting stores) → ARGB, or null when it is not a colour. */
    fun fromSetting(value: String): Int? = if (value.startsWith("#") && value.length == 7) parse(value) else null
}
