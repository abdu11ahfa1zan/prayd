# Prayd — draft 3
Open in Android Studio, sync, Build APK.

New in draft 3
- Qibla: falls back to accelerometer+magnetometer if there is no rotation sensor, shows a live
  "Compass N°" diagnostic line and a warning if no sensor data arrives
- Layout option: "Times only" (menu > Layout)
- Widgets: "Next prayer" (2x2) and "All prayers" (4x2 / 2x4, resizable). Background: Auto (device dark mode), White, Black, None
- App icon from branding/logo.svg (adaptive icon, also themed/monochrome on Android 13+)

Still to do
- Remove ads $1 is a STUB (Billing.buyRemoveAds). Needs Play Billing
- Ads use Google TEST ids (AndroidManifest.xml, Extras.kt)
- Open-Meteo's free geocoding is non-commercial: switch before monetizing
- Widgets use the device font (Inter can't be switched per widget); no live countdown
- Play Store needs a 512x512 PNG of the icon
