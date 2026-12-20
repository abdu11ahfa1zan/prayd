package com.prayd.app

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun QiblaScreen() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Loc.isOn(ctx)) }
    var loc by remember { mutableStateOf<Location?>(null) }
    var azimuth by remember { mutableFloatStateOf(0f) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        on = Loc.isOn(ctx)
    }

    LaunchedEffect(Unit) { if (!on) ask.launch(Loc.perms) }
    LaunchedEffect(on) { if (on) Loc.fetch(ctx) { loc = it } }

    DisposableEffect(on) {
        val sm = ctx.getSystemService(SensorManager::class.java)
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val r = FloatArray(9); val o = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(r, e.values)
                SensorManager.getOrientation(r, o)
                azimuth = Math.toDegrees(o[0].toDouble()).toFloat()
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (on && sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }

    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        val l = loc
        if (!on || l == null) {
            Text(if (!on) "Turn on location to use Qibla" else "Finding your location…")
            if (!on) TextButton(onClick = { on = Loc.isOn(ctx); if (!on) ask.launch(Loc.perms) }) { Text("Retry") }
        } else {
            val bearing = PrayerCalc.qiblaBearing(l.latitude, l.longitude).toFloat()
            val color = MaterialTheme.colorScheme.onBackground
            Canvas(Modifier.size(260.dp)) {
                val c = Offset(size.width / 2, size.height / 2)
                val r = size.minDimension / 2
                drawCircle(color, r, c, style = Stroke(3f))
                rotate(bearing - azimuth, c) {
                    val a = Path().apply {
                        moveTo(c.x, c.y - r * 0.85f)
                        lineTo(c.x - 22f, c.y + 10f)
                        lineTo(c.x + 22f, c.y + 10f)
                        close()
                    }
                    drawPath(a, color)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Qibla ${bearing.toInt()}°")
        }
    }
}
