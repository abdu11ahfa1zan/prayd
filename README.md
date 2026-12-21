# Prayd

A minimal prayer times app for Android. Five times, black and white, no clutter.

The "d" is for *daemon*: it sits quietly in the background and tells you when it's time.

<p align="center">
  <img src="docs/screenshots/times-only-dark.jpg" alt="Prayd showing five prayer times in the times-only layout, dark mode" width="280">
  &nbsp;&nbsp;
  <img src="docs/screenshots/menu-dark.jpg" alt="Prayd menu with school, font, layout and widget background options" width="280">
</p>
<p align="center"><sub>Times-only layout and the slide-out menu, dark mode, device default font.</sub></p>

---

## For users

### What it does

- **Five prayer times, calculated on your phone.** Fajr, Zuhr, Asr, Maghrib, Isha. Calculated once per day, no internet needed for the times themselves.
- **School of thought.** Ahl-e-Hadees, Hanafi, or Shafi'i / Maliki / Hanbali. This sets the Asr calculation. You choose it on first launch and can change it any time.
- **Reminders** for each prayer, with a switch in the menu.
- **Qibla compass.** Works only while your phone's location is on.
- **Two layouts.** *Names and times*, or *Times only*, which is just the five times in a list. The next prayer is bold.
- **Home-screen widgets.** A 2x2 "next prayer" widget and a resizable 4x2 / 2x4 widget with all five times. Background can be Auto (follows device dark mode), White, Black, or None.
- **Follows your device.** Dark and light mode come from your phone's setting. Choose between the **Inter** font and your **device default font**.
- **Strictly black and white.**

### Install

Prayd isn't on the Play Store yet. To install an APK yourself:

1. Download `app-debug.apk` (or a release APK) to your phone.
2. Open it and allow "Install unknown apps" for your browser or file manager when asked.
3. Open **Prayd** and follow the two setup steps.

Or from a computer, with USB debugging on:

```bash
adb install -r app-debug.apk
```

### First launch

1. **Pick your school of thought.**
2. **Location.** Prayd asks for permission once. If you decline, or location isn't available, type your city name and pick it from the list. You never have to enter coordinates.

You can change the school, location, font, layout and widget background later from the menu (top left).

### Notifications

Turn on **Notifications** in the menu and allow the permission prompt.

For reminders to arrive on the exact minute, Android 12 and newer may need **Alarms & reminders** allowed for Prayd (Settings > Apps > Prayd). Without it, reminders still arrive but can be a few minutes late. Some phone makers (Xiaomi, Samsung, OnePlus and others) also stop background apps, so set Prayd's battery usage to **Unrestricted** if reminders go missing.

### Widgets

Long-press your home screen, open **Widgets**, and find **Prayd**:

| Widget | Size | Shows |
|---|---|---|
| Next prayer | 2x2 | Your place, the next prayer's time and its name |
| All prayers | 4x2 or 2x4, resizable | All five times, next one in bold |

Widgets use the device font, and refresh at each prayer time and at midnight.

### Privacy

- Your location stays on your phone. It is used to calculate times and Qibla.
- If you search for a city by name, the text you type is sent to [Open-Meteo's geocoding API](https://open-meteo.com/en/docs/geocoding-api) to find its coordinates.
- The app contains an ad banner (Google AdMob), which has its own data practices. A one-time purchase to remove ads is planned.

### A note on accuracy

Times come from a standard astronomical approximation: Fajr and Isha at 18 degrees below the horizon, Maghrib at sunset, Asr by shadow length (factor 1, or 2 for Hanafi). Mosques and other apps often use different angles or add safety margins, so differences of a few minutes are normal. For anything important, check your local mosque's timetable.

---

## For developers

### Stack

- Kotlin, Jetpack Compose, Material 3
- Min SDK 26, target SDK 34
- Android Gradle Plugin 8.5.2, Kotlin 2.0.20, Gradle 8.9, JDK 17
- Google Play services: Ads and Location
- No other third-party dependencies. Inter is bundled as static font files.

### Build

**Android Studio:** open the project folder, let Gradle sync, then *Build > Generate App Bundles or APKs > Build APK(s)*. The APK ends up in `app/build/outputs/apk/debug/`.

**Command line:**

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk   # any JDK 17
export ANDROID_HOME=$HOME/Android/Sdk
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Use Gradle 8.9 for the wrapper. The newest Gradle releases are too new for AGP 8.5.2.

### Project layout

```
app/src/main/java/com/prayd/app/
  MainActivity.kt      Compose UI: onboarding, drawer menu, times screen, location dialog, theme
  PrayerCalc.kt        Prayer time and Qibla bearing math
  Settings.kt          SharedPreferences-backed, Compose-observable settings
  Qibla.kt             Compass screen (sensors, true-north correction)
  Geo.kt               City name -> coordinates (Open-Meteo)
  Extras.kt            Location helper, ad banner, billing stub
  Notifications.kt     Notification channel, alarm scheduler, boot receiver
  Widgets.kt           Both widget providers and the RemoteViews builder
app/src/main/res/
  layout/              Widget layouts (small, list vertical, list horizontal)
  xml/                 Widget provider info
  font/                Inter Light, Regular, Medium, Bold
  values(-night)/      Theme and widget colors
  drawable/, mipmap-anydpi-v26/   Adaptive launcher icon, widget backgrounds
branding/logo.svg      Source logo
licenses/              Third-party licenses (Inter, SIL OFL 1.1)
```

### How it works

- **Calculation** (`PrayerCalc.times`): solar declination and the equation of time are approximated from the day of year. Solar noon uses the device's timezone offset and your longitude. Each prayer is solar noon plus or minus the hour angle for its sun altitude (Fajr and Isha -18 degrees, Maghrib -0.833 degrees, Asr from the shadow factor). Results are rounded to the nearest minute. Values are clamped, so extreme latitudes don't crash, but no special high-latitude rule is applied.
- **Schools:** index 1 (Hanafi) uses Asr shadow factor 2. All others use 1.
- **Notifications:** `Scheduler.scheduleNext` sets one alarm for the next prayer. `AlarmReceiver` posts the notification and schedules the next one. `BootReceiver` reschedules after a reboot or an app update. It uses exact alarms when allowed and falls back to inexact ones.
- **Widgets:** `WidgetUpdater.updateAll` rebuilds every widget and sets one inexact alarm for the next prayer or midnight, whichever is first. The list widget picks its horizontal or vertical layout from the size the launcher reports. Auto and None backgrounds read colors from `values/colors.xml` and `values-night/colors.xml`, so they follow dark mode without an update.
- **Qibla:** uses the rotation vector sensor, or accelerometer plus magnetometer if that's missing. Heading is corrected to true north with `GeomagneticField`, remapped when the phone is held upright, and smoothed. The screen requires location to be on, and falls back to the saved position if no fresh fix arrives.
- **Location:** tries Google's fused provider first, then plain Android location, so it also works on phones without Google services.
- **Theme:** colors are pure black and white. Light or dark follows `isSystemInDarkTheme()`.

### Configuration before release

- **AdMob:** the manifest and `Extras.kt` use Google's *test* IDs. Replace both with your own.
- **Remove ads:** `Billing.buyRemoveAds` is a **stub** that unlocks immediately. Implement Play Billing with a one-time product (planned price: $1) before shipping.
- **City search:** Open-Meteo's free tier is for non-commercial use. Before monetizing, switch to a paid key, another geocoder, or a bundled offline city list.
- **Signing:** create a release keystore and keep it out of git (`*.jks` and `*.keystore` are in `.gitignore`).

### Permissions

| Permission | Why |
|---|---|
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Calculate times, Qibla |
| `POST_NOTIFICATIONS` | Prayer reminders (Android 13+) |
| `SCHEDULE_EXACT_ALARM` | Reminders on the exact minute |
| `RECEIVE_BOOT_COMPLETED` | Restore reminders and widgets after reboot |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Ads, city search |

### Known gaps and ideas

- Fajr and Isha angles are fixed at 18 degrees. A calculation-method picker (MWL, ISNA, Karachi and others) would be a natural next step.
- Qibla needs a real-device test for each sensor path. The screen shows a small `Compass N°` line to help debug.
- Widgets use the device font and have no live countdown.
- No tests yet. `PrayerCalc` is pure and easy to unit test against published timetables.
- Offline city list to replace the network search.
- A 512x512 Play Store icon and store listing.

### Contributing

Issues and pull requests are welcome. Keep the UI black and white, minimal, and free of extra screens.

### License

No license has been chosen yet, so all rights are reserved by default. Pick one before publishing (MIT or Apache-2.0 are common choices).

Third-party: the [Inter](https://rsms.me/inter/) typeface is licensed under the SIL Open Font License 1.1, see `licenses/Inter-OFL.txt`.
