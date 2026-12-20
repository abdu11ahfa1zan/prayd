package com.prayd.app

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.*

enum class Prayer(val label: String) {
    FAJR("Fajr"), ZUHR("Zuhr"), ASR("Asr"), MAGHRIB("Maghrib"), ISHA("Isha")
}

/** Kotlin port of your C++ calculation, with timezone from the device and abs() in Asr. */
object PrayerCalc {
    fun times(lat: Double, lon: Double, date: LocalDate, zone: ZoneId, asrFactor: Double,
              fajrAngle: Double = 18.0, ishaAngle: Double = 18.0): Map<Prayer, ZonedDateTime> {
        val tz = zone.rules.getOffset(date.atStartOfDay(zone).toInstant()).totalSeconds / 3600.0
        val n = Math.toRadians(360.0 / 365 * (date.dayOfYear - 81))
        val dec = Math.toRadians(23.45 * sin(n))
        val eot = 9.87 * sin(2 * n) - 7.53 * cos(n) - 1.5 * sin(n)
        val zuhr = 12 - eot / 60 - (lon - tz * 15) / 15
        val la = Math.toRadians(lat)

        // hours between solar noon and the sun reaching altitude `altDeg`
        fun ha(altDeg: Double): Double {
            val c = (sin(Math.toRadians(altDeg)) - sin(la) * sin(dec)) / (cos(la) * cos(dec))
            return Math.toDegrees(acos(c.coerceIn(-1.0, 1.0))) / 15
        }

        val asrAlt = Math.toDegrees(atan(1.0 / (asrFactor + tan(abs(la - dec)))))
        fun at(h: Double): ZonedDateTime =
            date.atStartOfDay(zone).plusMinutes(Math.round(h * 60))

        return mapOf(
            Prayer.FAJR to at(zuhr - ha(-fajrAngle)),
            Prayer.ZUHR to at(zuhr),
            Prayer.ASR to at(zuhr + ha(asrAlt)),
            Prayer.MAGHRIB to at(zuhr + ha(-0.833)),
            Prayer.ISHA to at(zuhr + ha(-ishaAngle)),
        )
    }

    fun next(s: Settings, now: ZonedDateTime = ZonedDateTime.now()): Pair<Prayer, ZonedDateTime>? {
        for (d in 0L..1L) {
            val t = times(s.lat, s.lon, now.toLocalDate().plusDays(d), now.zone, s.asrFactor)
            t.entries.filter { it.value.isAfter(now) }.minByOrNull { it.value }
                ?.let { return it.key to it.value }
        }
        return null
    }

    // Great-circle bearing to the Kaaba, degrees clockwise from true north.
    fun qiblaBearing(lat: Double, lon: Double): Double {
        val k1 = Math.toRadians(21.4225); val l1 = Math.toRadians(lat)
        val dl = Math.toRadians(39.8262 - lon)
        val y = sin(dl) * cos(k1)
        val x = cos(l1) * sin(k1) - sin(l1) * cos(k1) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }
}
