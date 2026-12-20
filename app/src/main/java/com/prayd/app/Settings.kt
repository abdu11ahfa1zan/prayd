package com.prayd.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class Settings(c: Context) {
    private val p = c.applicationContext.getSharedPreferences("prayd", Context.MODE_PRIVATE)

    private var _lat by mutableStateOf(p.getString("lat", "24.8608")!!.toDouble())
    private var _lon by mutableStateOf(p.getString("lon", "67.0104")!!.toDouble())
    private var _place by mutableStateOf(p.getString("place", "")!!)
    private var _school by mutableStateOf(p.getInt("school", 0))
    private var _font by mutableStateOf(p.getInt("font", 0))
    private var _layout by mutableStateOf(p.getInt("layout", 0))
    private var _widgetBg by mutableStateOf(p.getInt("widgetBg", 0))
    private var _notify by mutableStateOf(p.getBoolean("notify", false))
    private var _ads by mutableStateOf(p.getBoolean("adsRemoved", false))
    private var _setup by mutableStateOf(p.getBoolean("setupDone", false))

    var lat: Double get() = _lat; set(v) { _lat = v; p.edit().putString("lat", v.toString()).apply() }
    var lon: Double get() = _lon; set(v) { _lon = v; p.edit().putString("lon", v.toString()).apply() }
    var place: String get() = _place; set(v) { _place = v; p.edit().putString("place", v).apply() }
    var school: Int get() = _school; set(v) { _school = v; p.edit().putInt("school", v).apply() }
    var font: Int get() = _font; set(v) { _font = v; p.edit().putInt("font", v).apply() }
    var layout: Int get() = _layout; set(v) { _layout = v; p.edit().putInt("layout", v).apply() }
    var widgetBg: Int get() = _widgetBg; set(v) { _widgetBg = v; p.edit().putInt("widgetBg", v).apply() }
    var notify: Boolean get() = _notify; set(v) { _notify = v; p.edit().putBoolean("notify", v).apply() }
    var adsRemoved: Boolean get() = _ads; set(v) { _ads = v; p.edit().putBoolean("adsRemoved", v).apply() }
    var setupDone: Boolean get() = _setup; set(v) { _setup = v; p.edit().putBoolean("setupDone", v).apply() }

    companion object {
        // index -> label. Hanafi uses Asr shadow factor 2, the rest use 1.
        val schools = listOf("Ahl-e-Hadees", "Hanafi", "Shafi'i / Maliki / Hanbali")
        val fonts = listOf("Inter", "Device default")
        val layouts = listOf("Names and times", "Times only")
        val widgetBgs = listOf("Auto (device)", "White", "Black", "None")
    }
    val asrFactor: Double get() = if (school == 1) 2.0 else 1.0
}
