package com.prayd.app

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.ZoneId
import java.time.ZonedDateTime

object Notifier {
    private const val CH = "prayers"

    fun createChannel(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CH, "Prayer times", NotificationManager.IMPORTANCE_HIGH))
        }
    }

    @SuppressLint("MissingPermission")
    fun show(c: Context, name: String) {
        val nm = NotificationManagerCompat.from(c)
        if (!nm.areNotificationsEnabled()) return
        val n = NotificationCompat.Builder(c, CH)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Time for $name")
            .setAutoCancel(true)
            .build()
        nm.notify(name.hashCode(), n)
    }
}

object Scheduler {
    private fun pi(c: Context, name: String?): PendingIntent =
        PendingIntent.getBroadcast(c, 0,
            Intent(c, AlarmReceiver::class.java).putExtra("p", name),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Daily safety net: re-arms everything even if a prayer alarm was lost. */
    private fun rearmPi(c: Context): PendingIntent =
        PendingIntent.getBroadcast(c, 2,
            Intent(c, BootReceiver::class.java).setAction("com.prayd.app.REARM"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun cancel(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        am.cancel(pi(c, null))
        am.cancel(rearmPi(c))
    }

    /** Sets one alarm for the next upcoming prayer. The receiver calls this again after firing. */
    fun scheduleNext(c: Context) {
        val s = Settings(c)
        if (!s.notify) return cancel(c)
        val am = c.getSystemService(AlarmManager::class.java)

        PrayerCalc.next(s)?.let { (prayer, time) ->
            val ms = time.toInstant().toEpochMilli()
            val p = pi(c, prayer.label)
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, p)
            else
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, p)
        }

        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        var at = now.toLocalDate().atTime(3, 0).atZone(zone)
        if (!at.isAfter(now)) at = at.plusDays(1)
        am.setAndAllowWhileIdle(AlarmManager.RTC, at.toInstant().toEpochMilli(), rearmPi(c))
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Settings(c).notify) i.getStringExtra("p")?.let { Notifier.show(c, it) }
        Scheduler.scheduleNext(c)
    }
}

/** Runs after reboot, app update, clock or timezone change, exact-alarm permission change, and the daily re-arm. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Scheduler.scheduleNext(c)
        WidgetUpdater.updateAll(c)
    }
}
