BUILD
1. Install Android Studio (free), File > Open > select this CacheCleaner folder.
2. Let Gradle sync, then Build > Build APK(s) (or press Run with your phone plugged in, USB debugging on).
3. Install the APK on your phone.

FIRST USE
1. Open the app, tap "Open Accessibility settings", enable "Auto Cache Cleaner".
   (Xiaomi/Realme/Oppo etc: also allow Autostart + set Battery to "No restrictions" so the alarm fires.)
2. Tick the apps you want cleaned, pick a time, switch ON.
3. Tap "Clean now" once to test. Your screen will flash through Settings pages - that's normal.

If it doesn't tap on your phone: your language/brand uses different words.
Add them to STORAGE / CLEAR lists at the top of CleanerService.kt.

GET THE APK WITHOUT ANDROID STUDIO (GitHub)
1. Make a free account at github.com, create a new repository.
2. Upload all files from this folder (including the hidden .github folder) to it.
3. Open the "Actions" tab > "Build APK" > wait ~5 min until it turns green.
4. Open that run > Artifacts > download CacheCleaner-apk > unzip > app-debug.apk. Install it on your phone.
