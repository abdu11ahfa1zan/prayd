package com.prayd.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val s = Settings(this)
        Notifier.createChannel(this)
        Scheduler.scheduleNext(this)
        MobileAds.initialize(this)
        setContent { PraydApp(s) }
    }
}

// Strictly black and white.
private fun scheme(dark: Boolean): ColorScheme {
    val bg = if (dark) Color.Black else Color.White
    val fg = if (dark) Color.White else Color.Black
    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        background = bg, surface = bg, onBackground = fg, onSurface = fg,
        primary = fg, onPrimary = bg, outline = fg,
        surfaceVariant = bg, onSurfaceVariant = fg,
        surfaceContainerLow = bg, surfaceContainer = bg, surfaceContainerHigh = bg, surfaceContainerHighest = bg,
    )
}

private val Font = FontFamily.SansSerif // swap for Inter later: FontFamily(Font(R.font.inter_regular), ...)
private fun typo(): Typography {
    val b = Typography()
    return b.copy(
        titleLarge = b.titleLarge.copy(fontFamily = Font), titleMedium = b.titleMedium.copy(fontFamily = Font),
        bodyLarge = b.bodyLarge.copy(fontFamily = Font), bodyMedium = b.bodyMedium.copy(fontFamily = Font),
        labelLarge = b.labelLarge.copy(fontFamily = Font),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PraydApp(s: Settings) {
    val ctx = LocalContext.current
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf("times") }
    var showLoc by remember { mutableStateOf(false) }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        s.notify = ok
        if (ok) Scheduler.scheduleNext(ctx)
    }

    MaterialTheme(colorScheme = scheme(s.dark), typography = typo()) {
        val bg = MaterialTheme.colorScheme.background
        ModalNavigationDrawer(
            drawerState = drawer,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = bg) {
                    Text("Prayd", fontSize = 28.sp, fontWeight = FontWeight.Light,
                        modifier = Modifier.padding(24.dp))
                    MenuRow("Prayer times") { screen = "times"; scope.launch { drawer.close() } }
                    MenuRow("Qibla") { screen = "qibla"; scope.launch { drawer.close() } }
                    MenuRow("Location") { showLoc = true; scope.launch { drawer.close() } }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text("School", fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
                    Settings.schools.forEachIndexed { i, name ->
                        Row(Modifier.fillMaxWidth().clickable { s.school = i; Scheduler.scheduleNext(ctx) }
                            .padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = s.school == i, onClick = { s.school = i; Scheduler.scheduleNext(ctx) })
                            Text(name)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    SwitchRow("Notifications", s.notify) { on ->
                        if (!on) { s.notify = false; Scheduler.cancel(ctx) }
                        else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                                ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else { s.notify = true; Scheduler.scheduleNext(ctx) }
                    }
                    SwitchRow("Dark mode", s.dark) { s.dark = it }
                    if (!s.adsRemoved) {
                        HorizontalDivider(Modifier.padding(vertical = 12.dp))
                        MenuRow("Remove ads — \$1") { Billing.buyRemoveAds(s) }
                    }
                }
            }
        ) {
            Scaffold(
                containerColor = bg,
                topBar = {
                    TopAppBar(
                        title = { Text("Prayd", fontWeight = FontWeight.Light) },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawer.open() } }) {
                                Icon(Icons.Default.Menu, "Menu")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = bg, titleContentColor = MaterialTheme.colorScheme.onBackground,
                            navigationIconContentColor = MaterialTheme.colorScheme.onBackground),
                    )
                },
                bottomBar = { if (!s.adsRemoved) AdBanner() },
            ) { pad ->
                Box(Modifier.padding(pad).fillMaxSize()) {
                    if (screen == "qibla") QiblaScreen() else TimesScreen(s)
                }
            }
        }
        if (showLoc) LocationDialog(s) { showLoc = false }
    }
}

@Composable
fun MenuRow(label: String, onClick: () -> Unit) {
    Text(label, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
        .padding(horizontal = 24.dp, vertical = 14.dp))
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 17.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun TimesScreen(s: Settings) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    // computed once per day (and again only if location/school change)
    val times = remember(s.lat, s.lon, s.asrFactor, today) {
        PrayerCalc.times(s.lat, s.lon, today, zone, s.asrFactor)
    }
    val next = PrayerCalc.next(s)?.first
    val fmt = DateTimeFormatter.ofPattern("hh:mm a")
    Column(Modifier.fillMaxSize().padding(horizontal = 32.dp), Arrangement.Center) {
        Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), fontSize = 14.sp,
            modifier = Modifier.padding(bottom = 32.dp))
        Prayer.values().forEach { p ->
            val w = if (p == next) FontWeight.Bold else FontWeight.Light
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(p.label, fontSize = 24.sp, fontWeight = w)
                Text(times[p]!!.format(fmt), fontSize = 24.sp, fontWeight = w)
            }
        }
    }
}

@Composable
fun LocationDialog(s: Settings, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var lat by remember { mutableStateOf(s.lat.toString()) }
    var lon by remember { mutableStateOf(s.lon.toString()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        Loc.fetch(ctx) { lat = it.latitude.toString(); lon = it.longitude.toString() }
    }
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = MaterialTheme.colorScheme.background,
        title = { Text("Location") },
        text = {
            Column {
                OutlinedTextField(lat, { lat = it }, label = { Text("Latitude") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(lon, { lon = it }, label = { Text("Longitude") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                TextButton(onClick = { ask.launch(Loc.perms) }) { Text("Use my location") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = lat.toDoubleOrNull(); val o = lon.toDoubleOrNull()
                if (a != null && o != null && abs(a) <= 90 && abs(o) <= 180) {
                    s.lat = a; s.lon = o; Scheduler.scheduleNext(ctx); onDone()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}
