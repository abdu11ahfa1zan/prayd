package com.prayd.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

// Edit this before release: where docs/privacy.html is hosted (Google Play needs a public URL).
const val PRIVACY_URL = "https://YOUR-USERNAME.github.io/Prayd/privacy.html"

object Loc {
    val perms = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    private fun hasPerm(c: Context) = perms.any {
        ContextCompat.checkSelfPermission(c, it) == PackageManager.PERMISSION_GRANTED
    }

    fun isOn(c: Context) = hasPerm(c) &&
        LocationManagerCompat.isLocationEnabled(c.getSystemService(LocationManager::class.java))

    /** Google's fused provider first, then plain Android location (works without Google services). */
    @SuppressLint("MissingPermission")
    fun fetch(c: Context, onFail: () -> Unit = {}, onLoc: (Location) -> Unit) {
        if (!isOn(c)) { onFail(); return }
        val lm = c.getSystemService(LocationManager::class.java)

        fun platform() {
            val last = lm.getProviders(true)
                .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
            if (last != null) { onLoc(last); return }
            if (Build.VERSION.SDK_INT >= 30) {
                val prov = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                    .firstOrNull { lm.isProviderEnabled(it) }
                if (prov != null) {
                    runCatching {
                        lm.getCurrentLocation(prov, null, ContextCompat.getMainExecutor(c)) { loc ->
                            if (loc != null) onLoc(loc) else onFail()
                        }
                    }.onFailure { onFail() }
                    return
                }
            }
            onFail()
        }

        runCatching {
            LocationServices.getFusedLocationProviderClient(c)
                .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener { if (it != null) onLoc(it) else platform() }
                .addOnFailureListener { platform() }
        }.onFailure { platform() }
    }
}

object Billing {
    /** DRAFT STUB: unlocks instantly. Replace with Play Billing (one-time $1 product "remove_ads") before release. */
    fun buyRemoveAds(s: Settings) { s.adsRemoved = true }
}

@Composable
fun AdBanner() {
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(50.dp),
        factory = { ctx ->
            AdView(ctx).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = "ca-app-pub-3940256099942544/6300978111" // Google TEST banner id
                loadAd(AdRequest.Builder().build())
            }
        })
}
