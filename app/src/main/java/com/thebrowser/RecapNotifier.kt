package com.thebrowser

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.thebrowser.core.recap.RecapNotify
import com.thebrowser.core.state.StateStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Optional recap notifications; each kind has its own switch and all are off by default.
 * A daily inexact alarm (about 9 AM) wakes [RecapAlarmReceiver], which loads the on-device recap data, asks core's
 * [RecapNotify.due] what is new, and posts it. No server, no network, and no exact-alarm permission is used.
 * "Already announced" markers live in their own preferences so the app and the receiver never announce the same recap twice.
 */
object RecapNotifier {
    const val CHANNEL = "recaps"
    private const val PREFS = "recap_notified"
    private const val ALARM_CODE = 7700

    fun allowed(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun post(ctx: Context, id: Int, text: String, open: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Recaps and achievements", NotificationManager.IMPORTANCE_LOW))
        val intent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("recap", open)
        val pi = PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Hydrogen").setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(pi).setAutoCancel(true).build()
        runCatching { nm.notify(id, n) }
    }

    /** Posts whatever is due now. Safe to call from the app (on start) and from the receiver (in the background). */
    fun checkNow(ctx: Context) {
        val store = StateStore(ctx)
        val f = store.loadState().settings.features
        if (!f.recapNotifyWeekly && !f.recapNotifyAnnual) return
        if (!allowed(ctx)) return
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val due = RecapNotify.due(store.loadRecap(), f, LocalDate.now(), p.getString("week", "") ?: "", p.getInt("year", 0))
        due.forEach { d ->
            if (d.kind == "weekly") { post(ctx, 9001, d.text, "weekly"); p.edit().putString("week", d.key).apply() }
            else { post(ctx, 9002, d.text, "annual"); p.edit().putInt("year", d.key.toInt()).apply() }
        }
    }

    /** Schedules (or cancels) the daily check to match the switches. Call at app start, after changing a switch, and after boot. */
    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(ctx, ALARM_CODE, Intent(ctx, RecapAlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val f = StateStore(ctx).loadState().settings.features
        if (!f.recapNotifyWeekly && !f.recapNotifyAnnual) { am.cancel(pi); return }
        var first = LocalDateTime.now().withHour(9).withMinute(0).withSecond(0).withNano(0)
        if (!first.isAfter(LocalDateTime.now())) first = first.plusDays(1)
        am.setInexactRepeating(AlarmManager.RTC, first.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), AlarmManager.INTERVAL_DAY, pi)
    }
}

class RecapAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        Thread { try { RecapNotifier.checkNow(ctx.applicationContext) } finally { pending.finish() } }.start()
    }
}

/** Alarms are cleared by a reboot, so put the daily check back. */
class RecapBootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) { if (intent.action == Intent.ACTION_BOOT_COMPLETED) { RecapNotifier.schedule(ctx.applicationContext); PriceWatcher.schedule(ctx.applicationContext) } }
}
