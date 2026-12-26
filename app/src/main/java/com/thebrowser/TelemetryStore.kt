package com.thebrowser

import android.content.Context
import com.thebrowser.core.features.Telemetry
import com.thebrowser.core.features.TelemetryData
import com.thebrowser.core.state.AppJson
import kotlinx.coroutines.flow.MutableStateFlow

/** On-device telemetry counters. Nothing here uses the network. */
object TelemetryStore {
    val data = MutableStateFlow(TelemetryData())
    private var loaded = false

    @Synchronized fun load(ctx: Context): TelemetryData {
        if (!loaded) {
            val text = ctx.getSharedPreferences("telemetry", Context.MODE_PRIVATE).getString("data", null)
            data.value = text?.let { runCatching { AppJson.decodeFromString(TelemetryData.serializer(), it) }.getOrNull() } ?: TelemetryData()
            loaded = true
        }
        return data.value
    }

    @Synchronized fun change(ctx: Context, f: (TelemetryData) -> TelemetryData) {
        val old = load(ctx)
        val next = f(old)
        if (next == old) return
        data.value = next
        ctx.getSharedPreferences("telemetry", Context.MODE_PRIVATE).edit().putString("data", AppJson.encodeToString(TelemetryData.serializer(), next)).apply()
    }

    fun record(ctx: Context, category: String, event: String) = change(ctx) { Telemetry.record(it, category, event) }
}
