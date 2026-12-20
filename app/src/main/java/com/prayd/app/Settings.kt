package com.prayd.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class Settings(c: Context) {
    private val p = c.applicationContext.getSharedPreferences("prayd", Context.MODE_PRIVATE)

    private var _lat by mutableStateOf(p.getString("lat", "24.8608")!!.toDouble())   // Karachi default
    private var _lon by mutableStateOf(p.getString("lon", "67.0104")!!.toDouble())
    private var _school by mutableStateOf(p.getInt("school", 0))
    private var _notify by mutableStateOf(p.getBoolean("notify", false))
    private var _dark by mutableStateOf(p.getBoolean("dark", false))
    private var _ads by mutableStateOf(p.getBoolean("adsRemoved", false))

    var lat: Double get() = _lat; set(v) { _lat = v; p.edit().putString("lat", v.toString()).apply() }
    var lon: Double get() = _lon; set(v) { _lon = v; p.edit().putString("lon", v.toString()).apply() }
    var school: Int get() = _school; set(v) { _school = v; p.edit().putInt("school", v).apply() }
    var notify: Boolean get() = _notify; set(v) { _notify = v; p.edit().putBoolean("notify", v).apply() }
    var dark: Boolean get() = _dark; set(v) { _dark = v; p.edit().putBoolean("dark", v).apply() }
    var adsRemoved: Boolean get() = _ads; set(v) { _ads = v; p.edit().putBoolean("adsRemoved", v).apply() }

    companion object {
        // index -> label. Hanafi uses Asr shadow factor 2, the rest use 1.
        val schools = listOf("Ahl-e-Hadees", "Hanafi", "Shafi'i / Maliki / Hanbali")
    }
    val asrFactor: Double get() = if (school == 1) 2.0 else 1.0
}
