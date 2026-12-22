package com.prayd.app

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val s = Settings(this)
        Notifier.createChannel(this)
        Scheduler.scheduleNext(this)
        WidgetUpdater.updateAll(this)
        Billing.start(this, s)
        setContent { PraydApp(s) }
    }

    override fun onResume() {
        super.onResume()
        Billing.refresh()   // picks up pending purchases that completed, restores and refunds
    }
}

// Strictly black and white. Light/dark follows the device.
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

private val InterFamily = FontFamily(
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private fun typo(f: FontFamily): Typography {
    val b = Typography()
    fun TextStyle.w() = copy(fontFamily = f)
    return Typography(
        displayLarge = b.displayLarge.w(), displayMedium = b.displayMedium.w(), displaySmall = b.displaySmall.w(),
        headlineLarge = b.headlineLarge.w(), headlineMedium = b.headlineMedium.w(), headlineSmall = b.headlineSmall.w(),
        titleLarge = b.titleLarge.w(), titleMedium = b.titleMedium.w(), titleSmall = b.titleSmall.w(),
        bodyLarge = b.bodyLarge.w(), bodyMedium = b.bodyMedium.w(), bodySmall = b.bodySmall.w(),
        labelLarge = b.labelLarge.w(), labelMedium = b.labelMedium.w(), labelSmall = b.labelSmall.w(),
    )
}

@Composable
fun PraydApp(s: Settings) {
    val family = if (s.font == 0) InterFamily else FontFamily.Default
    var introDone by rememberSaveable { mutableStateOf(false) }   // plays on every launch
    MaterialTheme(colorScheme = scheme(isSystemInDarkTheme()), typography = typo(family)) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            when {
                !introDone -> Intro { introDone = true }
                !s.setupDone -> Onboarding(s)
                else -> MainShell(s)
            }
        }
    }
}

// ---------- first-run setup: school, then location (asked once, else city) ----------

@Composable
fun Onboarding(s: Settings) {
    val ctx = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var pick by remember { mutableIntStateOf(-1) }
    var city by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun finish(lat: Double, lon: Double, place: String) {
        s.lat = lat; s.lon = lon; s.place = place
        s.setupDone = true
        Scheduler.scheduleNext(ctx)
        WidgetUpdater.updateAll(ctx)
    }

    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (Loc.isOn(ctx)) {
            busy = true
            Loc.fetch(ctx, onFail = { busy = false; city = true }) { finish(it.latitude, it.longitude, "Current location") }
        } else city = true
    }

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.Center) {
        if (step == 0) {
            Text("Welcome to Prayd", fontSize = 28.sp, fontWeight = FontWeight.Light)
            Text("Which school of thought do you follow?", modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
            Settings.schools.forEachIndexed { i, name ->
                Row(Modifier.fillMaxWidth().clickable { pick = i }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = pick == i, onClick = { pick = i })
                    Text(name, fontSize = 18.sp)
                }
            }
            Text("You can change this later in the menu.", fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
            Spacer(Modifier.height(24.dp))
            Button(enabled = pick >= 0, onClick = { s.school = pick; step = 1 }) { Text("Continue") }
        } else {
            Text("Location", fontSize = 28.sp, fontWeight = FontWeight.Light)
            Text("Prayd needs your location to work out prayer times.",
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
            when {
                busy -> Text("Finding your location…")
                !city -> {
                    Button(onClick = { ask.launch(Loc.perms) }) { Text("Allow location") }
                    TextButton(onClick = { city = true }) { Text("Enter my city instead") }
                }
                else -> {
                    Text("Type your city", modifier = Modifier.padding(bottom = 8.dp))
                    CitySearch { finish(it.lat, it.lon, it.name) }
                }
            }
        }
    }
}

@Composable
fun CitySearch(onPick: (Place) -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var custom by remember { mutableStateOf(false) }
    LaunchedEffect(q) { results = Cities.search(ctx, q) }   // offline, instant
    Column {
        OutlinedTextField(q, { q = it }, label = { Text("City") }, singleLine = true)
        results.forEach { p ->
            Text(p.name, modifier = Modifier.fillMaxWidth().clickable { onPick(p) }.padding(vertical = 12.dp))
        }
        if (q.trim().length >= 2 && results.isEmpty()) Text("No match", fontSize = 13.sp)
        TextButton(onClick = { custom = !custom }) { Text("City not included?") }
        if (custom) CustomCoords(onPick)
    }
}

@Composable
fun CustomCoords(onPick: (Place) -> Unit) {
    var name by remember { mutableStateOf("") }
    var lat by remember { mutableStateOf("") }
    var lon by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    Column {
        Text("Enter your own coordinates in decimal degrees, for example 24.8608 and 67.0104. " +
            "Use a minus sign for south or west.", fontSize = 12.sp)
        OutlinedTextField(name, { name = it }, label = { Text("Place name (optional)") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(lat, { lat = it }, label = { Text("Latitude") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(lon, { lon = it }, label = { Text("Longitude") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        TextButton(onClick = {
            val a = lat.trim().replace(',', '.').toDoubleOrNull()
            val o = lon.trim().replace(',', '.').toDoubleOrNull()
            if (a == null || o == null || a < -90.0 || a > 90.0 || o < -180.0 || o > 180.0)
                err = "Latitude must be between -90 and 90, longitude between -180 and 180."
            else onPick(Place(name.trim().ifBlank { "Custom location" }, a, o))
        }) { Text("Use these coordinates") }
        if (err.isNotEmpty()) Text(err, fontSize = 12.sp)
    }
}

// ---------- main app ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShell(s: Settings) {
    val ctx = LocalContext.current
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf("times") }
    var showLoc by remember { mutableStateOf(false) }
    var showNotifyInfo by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        s.notify = ok
        if (ok) { Scheduler.scheduleNext(ctx); showNotifyInfo = true }
    }
    val bg = MaterialTheme.colorScheme.background
    val activity = ctx as? android.app.Activity
    // Ask for ad consent (where the law requires it) only after setup, and never once ads are removed.
    LaunchedEffect(s.adsRemoved) {
        if (!s.adsRemoved && activity != null) Consent.gather(activity)
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = bg) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Prayd", fontSize = 28.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(24.dp))
                    MenuRow("Prayer times") { screen = "times"; scope.launch { drawer.close() } }
                    MenuRow("Qibla") { screen = "qibla"; scope.launch { drawer.close() } }
                    MenuRow("Location") { showLoc = true; scope.launch { drawer.close() } }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text("School", fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
                    Settings.schools.forEachIndexed { i, name ->
                        ChoiceRow(name, s.school == i) { s.school = i; Scheduler.scheduleNext(ctx); WidgetUpdater.updateAll(ctx) }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text("Font", fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
                    Settings.fonts.forEachIndexed { i, name -> ChoiceRow(name, s.font == i) { s.font = i } }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text("Layout", fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
                    Settings.layouts.forEachIndexed { i, name -> ChoiceRow(name, s.layout == i) { s.layout = i } }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text("Widget background", fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
                    Settings.widgetBgs.forEachIndexed { i, name ->
                        ChoiceRow(name, s.widgetBg == i) { s.widgetBg = i; WidgetUpdater.updateAll(ctx) }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    SwitchRow("Notifications", s.notify) { on ->
                        if (!on) { s.notify = false; Scheduler.cancel(ctx) }
                        else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                                ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else { s.notify = true; Scheduler.scheduleNext(ctx); showNotifyInfo = true }
                    }
                    Text("Reminders can be delayed by battery saver, Do Not Disturb or phone-maker battery limits.",
                        fontSize = 12.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
                    if (!s.adsRemoved) {
                        HorizontalDivider(Modifier.padding(vertical = 12.dp))
                        MenuRow(Billing.price?.let { "Remove ads — $it" } ?: "Remove ads") {
                            activity?.let { Billing.buy(it) }
                        }
                        MenuRow("Restore purchase") { Billing.restore(ctx) }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    MenuRow("Privacy policy") {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) }
                    }
                    if (!s.adsRemoved && Consent.privacyOptionsRequired) {
                        MenuRow("Ad privacy choices") { activity?.let { Consent.showPrivacyOptions(it) } }
                    }
                    MenuRow("About and credits") { showAbout = true; scope.launch { drawer.close() } }
                    Spacer(Modifier.height(24.dp))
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
                        IconButton(onClick = { scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Menu") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = bg, titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground),
                )
            },
            bottomBar = { if (!s.adsRemoved && Consent.adsReady) Box(Modifier.navigationBarsPadding()) { AdBanner() } },
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                if (screen == "qibla") QiblaScreen(s) else TimesScreen(s)
            }
        }
    }
    if (showLoc) LocationDialog(s) { showLoc = false }
    if (showNotifyInfo) NotifyInfoDialog { showNotifyInfo = false }
    if (showAbout) AboutDialog { showAbout = false }
}

@Composable
fun MenuRow(label: String, onClick: () -> Unit) {
    Text(label, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
        .padding(horizontal = 24.dp, vertical = 14.dp))
}

@Composable
fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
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
    if (s.layout == 1) {
        // "Times only": no names, no date, just the five times in order
        Column(Modifier.fillMaxSize().padding(horizontal = 32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Prayer.values().forEach { p ->
                Text(times[p]!!.format(fmt), fontSize = 40.sp,
                    fontWeight = if (p == next) FontWeight.Bold else FontWeight.Light,
                    modifier = Modifier.padding(vertical = 14.dp))
            }
        }
    } else {
        Column(Modifier.fillMaxSize().padding(horizontal = 32.dp), Arrangement.Center) {
            Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), fontSize = 14.sp)
            if (s.place.isNotBlank()) Text(s.place, fontSize = 14.sp)
            Spacer(Modifier.height(32.dp))
            Prayer.values().forEach { p ->
                val w = if (p == next) FontWeight.Bold else FontWeight.Light
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.label, fontSize = 24.sp, fontWeight = w)
                    Text(times[p]!!.format(fmt), fontSize = 24.sp, fontWeight = w)
                }
            }
        }
    }
}

@Composable
fun LocationDialog(s: Settings, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (!Loc.isOn(ctx)) msg = "Location is off or not allowed"
        else {
            msg = "Finding your location…"
            Loc.fetch(ctx, onFail = { msg = "Couldn't get a fix. Try a city." }) {
                s.lat = it.latitude; s.lon = it.longitude; s.place = "Current location"
                Scheduler.scheduleNext(ctx); WidgetUpdater.updateAll(ctx); onDone()
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = MaterialTheme.colorScheme.background,
        title = { Text("Location") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TextButton(onClick = { ask.launch(Loc.perms) }) { Text("Use my location") }
                if (msg.isNotEmpty()) Text(msg, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                CitySearch { p ->
                    s.lat = p.lat; s.lon = p.lon; s.place = p.name
                    Scheduler.scheduleNext(ctx); WidgetUpdater.updateAll(ctx); onDone()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Close") } },
    )
}


@Composable
fun NotifyInfoDialog(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val needExact = Build.VERSION.SDK_INT >= 31 &&
        !ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = MaterialTheme.colorScheme.background,
        title = { Text("Reminders can be delayed") },
        text = {
            Text("Android and some phone makers delay or block background alerts to save battery. " +
                "Prayd can't prevent this, so a reminder may arrive late or not at all. " +
                "Please don't rely on it alone for prayer times.\n\n" +
                if (needExact) "For on-time reminders, allow exact alarms for Prayd."
                else "For best results, set Prayd's battery usage to Unrestricted in your phone's app settings.")
        },
        confirmButton = {
            TextButton(onClick = {
                val uri = Uri.parse("package:" + ctx.packageName)
                val i = if (needExact) Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri)
                        else Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)
                runCatching { ctx.startActivity(i) }
                onDone()
            }) { Text(if (needExact) "Open settings" else "App settings") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("OK") } },
    )
}

@Composable
fun AboutDialog(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = MaterialTheme.colorScheme.background,
        title = { Text("Prayd $version") },
        text = {
            Text("Prayer times are calculated on your phone.\n\n" +
                "City data: GeoNames (geonames.org), licensed CC BY 4.0, via github.com/joelacus/world-cities.\n\n" +
                "Font: Inter, SIL Open Font License 1.1.")
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Close") } },
    )
}
