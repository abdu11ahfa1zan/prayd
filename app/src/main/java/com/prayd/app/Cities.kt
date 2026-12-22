package com.prayd.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale

data class Place(val name: String, val lat: Double, val lon: Double)

/** Offline city search over assets/cities.tsv (name, country code, lat, lon). */
object Cities {
    private class Row(val name: String, val key: String, val cc: String, val lat: Double, val lon: Double)

    private val accents = Regex("\\p{M}+")
    private var rows: List<Row>? = null
    private var countries: Map<String, String> = emptyMap()

    private fun norm(s: String) =
        accents.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "").lowercase().trim()

    @Synchronized
    private fun load(c: Context): List<Row> {
        rows?.let { return it }
        countries = c.assets.open("countries.tsv").bufferedReader().useLines { seq ->
            seq.mapNotNull { l -> l.split('\t').takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
        }
        val list = c.assets.open("cities.tsv").bufferedReader().useLines { seq ->
            seq.mapNotNull { l ->
                val p = l.split('\t')
                if (p.size < 4) null else Row(p[0], norm(p[0]), p[1], p[2].toDouble(), p[3].toDouble())
            }.toList()
        }
        rows = list
        return list
    }

    suspend fun search(c: Context, query: String): List<Place> = withContext(Dispatchers.Default) {
        val q = norm(query)
        if (q.length < 2) return@withContext emptyList()
        val home = Locale.getDefault().country
        val exact = ArrayList<Row>(); val starts = ArrayList<Row>(); val contains = ArrayList<Row>()
        for (r in load(c)) when {
            r.key == q -> exact += r
            r.key.startsWith(q) -> starts += r
            r.key.contains(q) -> contains += r
        }
        // phone's own country first, then shorter (closer) names
        val order = compareBy<Row>({ it.cc != home }, { it.key.length })
        val picked = (exact.sortedWith(order) + starts.sortedWith(order) + contains.sortedWith(order)).take(8)
        val labels = picked.map { "${it.name}, ${countries[it.cc] ?: it.cc}" }
        picked.mapIndexed { i, r ->
            // same name twice in one country: add coordinates so they can be told apart
            val dup = labels.count { it == labels[i] } > 1
            Place(if (dup) "${labels[i]} (%.2f, %.2f)".format(Locale.US, r.lat, r.lon) else labels[i], r.lat, r.lon)
        }
    }
}
