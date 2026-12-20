package com.prayd.app

import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun QiblaScreen(s: Settings) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Loc.isOn(ctx)) }
    var pos by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var heading by remember { mutableFloatStateOf(0f) }   // degrees clockwise from TRUE north
    var source by remember { mutableStateOf("") }
    var gotData by remember { mutableStateOf(false) }
    var waited by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        on = Loc.isOn(ctx)
    }

    LaunchedEffect(Unit) { if (!on) ask.launch(Loc.perms) }
    // Location must be on. If it can't get a fresh fix, fall back to the saved position.
    LaunchedEffect(on) {
        if (on) Loc.fetch(ctx, onFail = { pos = s.lat to s.lon }) { pos = it.latitude to it.longitude }
    }

    val p = pos
    DisposableEffect(on, p) {
        gotData = false; waited = false
        val sm = ctx.getSystemService(SensorManager::class.java)
        val rot = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        source = when {
            rot != null -> "rotation sensor"
            acc != null && mag != null -> "accelerometer + magnetometer"
            else -> "none"
        }
        val decl = if (p != null)
            GeomagneticField(p.first.toFloat(), p.second.toFloat(), 0f, System.currentTimeMillis()).declination
        else 0f
        val g = FloatArray(3); val m = FloatArray(3)

        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val r = FloatArray(9); val o = FloatArray(3)
                when (e.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> SensorManager.getRotationMatrixFromVector(r, e.values)
                    Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_MAGNETIC_FIELD -> {
                        val t = if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) g else m
                        for (i in 0..2) t[i] = if (t[i] == 0f) e.values[i] else t[i] * 0.85f + e.values[i] * 0.15f
                        if (!SensorManager.getRotationMatrix(r, null, g, m)) return
                    }
                    else -> return
                }
                SensorManager.getOrientation(r, o)
                if (abs(Math.toDegrees(o[1].toDouble())) > 45) {      // phone held upright
                    val r2 = FloatArray(9)
                    SensorManager.remapCoordinateSystem(r, SensorManager.AXIS_X, SensorManager.AXIS_Z, r2)
                    SensorManager.getOrientation(r2, o)
                }
                val h = (Math.toDegrees(o[0].toDouble()).toFloat() + decl + 720) % 360
                val d = ((h - heading + 540) % 360) - 180             // shortest turn, smoothed
                heading = (heading + d * 0.2f + 360) % 360
                gotData = true
            }
            override fun onAccuracyChanged(sensor: Sensor?, a: Int) {}
        }
        if (on && p != null) {
            if (rot != null) sm.registerListener(l, rot, SensorManager.SENSOR_DELAY_GAME)
            else if (acc != null && mag != null) {
                sm.registerListener(l, acc, SensorManager.SENSOR_DELAY_GAME)
                sm.registerListener(l, mag, SensorManager.SENSOR_DELAY_GAME)
            }
        }
        onDispose { sm.unregisterListener(l) }
    }
    LaunchedEffect(on, p) { delay(2500); waited = true }

    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        when {
            !on -> {
                Text("Turn on location to use Qibla")
                TextButton(onClick = { on = Loc.isOn(ctx); if (!on) ask.launch(Loc.perms) }) { Text("Retry") }
            }
            source == "none" -> Text("This phone has no compass sensor")
            p == null -> Text("Finding your location…")
            else -> {
                val bearing = PrayerCalc.qiblaBearing(p.first, p.second).toFloat()
                val diff = ((bearing - heading + 540) % 360) - 180
                val color = MaterialTheme.colorScheme.onBackground
                Canvas(Modifier.size(260.dp)) {
                    val c = Offset(size.width / 2, size.height / 2)
                    val r = size.minDimension / 2
                    drawCircle(color, r, c, style = Stroke(3f))
                    rotate(bearing - heading, c) {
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
                Text(if (abs(diff) < 3) "Facing Qibla" else "Qibla ${bearing.toInt()}°",
                    fontSize = 20.sp, fontWeight = if (abs(diff) < 3) FontWeight.Bold else FontWeight.Light)
                Text("Hold the phone flat or upright", fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                // small diagnostic line: if this number never changes, the sensor isn't delivering data
                Text("Compass ${heading.toInt()}° · $source", fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                if (waited && !gotData)
                    Text("No compass readings received", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
