# Prayd — draft 1
Open this folder in Android Studio (it will generate the Gradle wrapper and sync), then Run.

Status
- Prayer list, drawer, dark/light switch, school choice, location dialog: done
- Qibla (needs location on): done, uses magnetic north (no declination correction yet)
- Notifications: one exact alarm for the next prayer, rescheduled after each fire and on boot
- Ads: Google TEST ids. Replace in AndroidManifest.xml and Extras.kt with your AdMob ids
- Remove ads $1: STUB in Billing.buyRemoveAds. Needs Play Billing before release
- No launcher icon yet: drop your logo into res/mipmap and set android:icon in the manifest
