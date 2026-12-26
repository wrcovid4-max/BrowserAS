package com.thebrowser.ui

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.thebrowser.R
import kotlin.math.PI
import kotlin.math.sin

/**
 * How full the logo starts, from Android's own estimate of the connection's download speed.
 * Nothing is downloaded to find this out.
 */
fun logoFillStart(context: Context): Float {
    val kbps = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }?.linkDownstreamBandwidthKbps
    }.getOrNull() ?: 0
    return when {
        kbps >= 20_000 -> 0.75f   // fast
        kbps >= 5_000 -> 0.50f    // medium
        kbps >= 1_500 -> 0.25f    // slow
        else -> 0f                // very slow or unknown
    }
}

/** The Hydrogen mark, faint when empty, filling from the bottom like a liquid. [level] is 0f..1f. */
@Composable
fun LogoFill(level: Float, size: Dp, modifier: Modifier = Modifier) {
    val wave = rememberInfiniteTransition(label = "liquid")
    val phase by wave.animateFloat(
        initialValue = 0f, targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val mark = painterResource(R.drawable.ic_hydrogen_mark)
    Box(modifier.size(size).semantics { contentDescription = "Loading" }) {
        Image(mark, null, Modifier.fillMaxSize().alpha(0.16f))
        Image(
            mark, null,
            Modifier.fillMaxSize().drawWithContent {
                val full = level.coerceIn(0f, 1f)
                if (full <= 0f) return@drawWithContent
                // The artwork runs from about 7% to 93% of its square.
                val surface = this.size.height * (0.93f - 0.86f * full)
                val height = this.size.height * 0.025f * ((1f - full) * 4f).coerceAtMost(1f)
                val liquid = Path().apply {
                    moveTo(0f, surface)
                    for (i in 0..24) {
                        val f = i / 24f
                        lineTo(this@drawWithContent.size.width * f, surface + height * sin(f * 2f * PI.toFloat() + phase))
                    }
                    lineTo(this@drawWithContent.size.width, this@drawWithContent.size.height)
                    lineTo(0f, this@drawWithContent.size.height)
                    close()
                }
                clipPath(liquid) { this@drawWithContent.drawContent() }
            },
        )
    }
}
