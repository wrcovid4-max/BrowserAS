package com.thebrowser.core.features

/** Adds up sideways trackpad movement and says when it amounts to "go back" or "go forward". */
class SwipeNav(private val threshold: Float, private val gapMs: Long = 400) {
    enum class Go { Back, Forward }
    private var total = 0f
    private var last = 0L
    private var fired = false

    /** [dx] is negative when the person swipes towards "back". One swipe gives at most one result. */
    fun add(dx: Float, time: Long): Go? {
        if (time - last > gapMs) { total = 0f; fired = false }
        last = time
        total += dx
        if (fired || kotlin.math.abs(total) < threshold) return null
        fired = true
        return if (total < 0) Go.Back else Go.Forward
    }
}
