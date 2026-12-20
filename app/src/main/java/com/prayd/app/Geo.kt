package com.prayd.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Place(val name: String, val lat: Double, val lon: Double)

object Geo {
    /** City name -> up to 5 matches. Returns null on network failure, empty list if nothing matched. */
    suspend fun search(query: String): List<Place>? = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://geocoding-api.open-meteo.com/v1/search?count=5&language=en&format=json&name=" +
                URLEncoder.encode(query, "UTF-8"))
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000; readTimeout = 8000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONObject(body).optJSONArray("results")
            if (arr == null) emptyList<Place>() else (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Place(
                    listOf(o.optString("name"), o.optString("admin1"), o.optString("country"))
                        .filter { it.isNotBlank() }.joinToString(", "),
                    o.getDouble("latitude"), o.getDouble("longitude"))
            }
        }.getOrNull()
    }
}
