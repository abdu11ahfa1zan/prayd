package com.prayd.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class SmallWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = WidgetUpdater.updateAll(c)
}

class ListWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = WidgetUpdater.updateAll(c)
    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle) =
        WidgetUpdater.updateAll(c)
}

class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = WidgetUpdater.updateAll(c)
}

object WidgetUpdater {
    private val withAmPm = DateTimeFormatter.ofPattern("h:mm a")
    private val short = DateTimeFormatter.ofPattern("h:mm")
    private val ampmOnly = DateTimeFormatter.ofPattern("a")

    fun updateAll(c: Context) {
        val mgr = AppWidgetManager.getInstance(c)
        val smallIds = mgr.getAppWidgetIds(ComponentName(c, SmallWidget::class.java))
        val listIds = mgr.getAppWidgetIds(ComponentName(c, ListWidget::class.java))
        val s = Settings(c)
        for (id in smallIds) mgr.updateAppWidget(id, buildSmall(c, s))
        for (id in listIds) mgr.updateAppWidget(id, buildList(c, s, mgr.getAppWidgetOptions(id)))
        scheduleTick(c, s, smallIds.isNotEmpty() || listIds.isNotEmpty())
    }

    // Background: 0 auto (follows device dark mode), 1 white, 2 black, 3 none.
    // Auto and None take their colors from res/values(-night)/colors.xml, so they follow dark mode live.
    private fun style(v: RemoteViews, s: Settings, textIds: List<Int>) {
        when (s.widgetBg) {
            1 -> { v.setInt(R.id.root, "setBackgroundResource", R.drawable.widget_bg_white)
                   textIds.forEach { v.setTextColor(it, Color.BLACK) } }
            2 -> { v.setInt(R.id.root, "setBackgroundResource", R.drawable.widget_bg_black)
                   textIds.forEach { v.setTextColor(it, Color.WHITE) } }
            3 -> v.setInt(R.id.root, "setBackgroundResource", 0)
            else -> v.setInt(R.id.root, "setBackgroundResource", R.drawable.widget_bg_auto)
        }
    }

    private fun openApp(c: Context) = PendingIntent.getActivity(
        c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun bold(t: String, on: Boolean): CharSequence = SpannableString(t).apply {
        if (on) setSpan(StyleSpan(Typeface.BOLD), 0, t.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun buildSmall(c: Context, s: Settings): RemoteViews {
        val v = RemoteViews(c.packageName, R.layout.widget_small)
        val nx = PrayerCalc.next(s)
        v.setTextViewText(R.id.place, s.place.ifBlank { "Prayd" })
        v.setTextViewText(R.id.time, nx?.second?.format(short) ?: "--")
        v.setTextViewText(R.id.name, nx?.first?.label ?: "")
        v.setTextViewText(R.id.ampm, nx?.second?.format(ampmOnly) ?: "")
        style(v, s, listOf(R.id.place, R.id.time, R.id.name, R.id.ampm))
        v.setOnClickPendingIntent(R.id.root, openApp(c))
        return v
    }

    private fun buildList(c: Context, s: Settings, o: Bundle): RemoteViews {
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
        val horizontal = w >= h * 1.3
        val v = RemoteViews(c.packageName, if (horizontal) R.layout.widget_list_h else R.layout.widget_list_v)
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val times = PrayerCalc.times(s.lat, s.lon, today, zone, s.asrFactor)
        val nx = PrayerCalc.next(s)
        val fmt = if (horizontal || w < 150) short else withAmPm
        val nameIds = listOf(R.id.n0, R.id.n1, R.id.n2, R.id.n3, R.id.n4)
        val timeIds = listOf(R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4)
        val all = mutableListOf<Int>()
        Prayer.values().forEachIndexed { i, p ->
            val isNext = nx != null && nx.first == p && nx.second.toLocalDate() == today
            v.setTextViewText(nameIds[i], bold(p.label, isNext))
            v.setTextViewText(timeIds[i], bold(times[p]!!.format(fmt), isNext))
            all += nameIds[i]; all += timeIds[i]
        }
        style(v, s, all)
        v.setOnClickPendingIntent(R.id.root, openApp(c))
        return v
    }

    /** One inexact alarm at the next prayer (or midnight) so the highlight and date roll over. */
    private fun scheduleTick(c: Context, s: Settings, any: Boolean) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(c, 1, Intent(c, WidgetTickReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (!any) { am.cancel(pi); return }
        val now = ZonedDateTime.now()
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusMinutes(1).toInstant().toEpochMilli()
        val nextMs = PrayerCalc.next(s, now)?.second?.toInstant()?.toEpochMilli()?.plus(3000)
        am.setAndAllowWhileIdle(AlarmManager.RTC, minOf(midnight, nextMs ?: Long.MAX_VALUE), pi)
    }
}
