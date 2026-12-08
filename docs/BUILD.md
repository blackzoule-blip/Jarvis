# Build, install, release

## A. Debug APK with GitHub Actions (no Android Studio)
1. Create a private GitHub repo and push this project (the `.gitignore` keeps `local.properties` out).
2. Open **Actions > Build debug APK > Run workflow** (it also runs on every push to `main`).
3. When it finishes, open the run and download the **jarvis-debug-apk** artifact (a zip containing `app-debug.apk`). If the run fails, open the log, copy the error, and send it to me.
Unit tests run first; failing tests stop the build and upload a report.

## B. Debug APK with Android Studio
1. Install Android Studio (current stable), **File > Open** the project folder, let Gradle sync (needs internet; JDK 17 is bundled).
2. **Build > Build APK(s)**, or press Run with a phone connected (USB debugging on). APK: `app/build/outputs/apk/debug/app-debug.apk`.
Command line: `gradle assembleDebug` (Gradle 8.7). If you want a wrapper: `gradle wrapper --gradle-version 8.7`.

## C. Install the APK
- **On the phone:** copy the APK over, open it, allow "Install unknown apps" for the app you opened it from, tap Install.
- **From a computer:** `adb install -r app-debug.apk`.
Debug builds are signed with a debug key; updating from a differently signed build requires uninstalling first.

## D. Signed release APK
1. Make a keystore once (keep it and its passwords safe; losing it means you can't update the app):
   `keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias jarvis`
2. Local build: put `KEYSTORE_FILE=release.jks`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` in `local.properties`, then `gradle assembleRelease`. Output: `app/build/outputs/apk/release/`.
3. GitHub build: add repository secrets `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, then push a tag like `v0.7.0` or run **Build signed release APK**.
Without signing values the release build is unsigned and can't be installed.
Release builds use R8 shrinking and have not been device-tested: run the checklist on the release APK too. If something works in debug but not release, send me the logcat; the fix is usually a keep rule in `app/proguard-rules.pro`.
For Play Store you need an app bundle (`gradle bundleRelease`), a privacy policy and a data-safety form (see About screen for the data flows).

## E. API configuration
| Setting | Where | Notes |
|---|---|---|
| Groq key + model | Chat > gear | Use **Load models**; nothing is hardcoded |
| Fish Audio key, voice ID, model | Voice settings | Voice ID must be a Fish Audio ID; blank = default voice. Model defaults to `s3-pro` (change if Fish renames it) |
| Proxy base URLs | Same screens | HTTPS only. Blank = official APIs |
| Weather | Tools > Weather | Open-Meteo, no key |
Optional proxy: deploy `server/worker.js` to Cloudflare Workers, set secrets `APP_TOKEN`, `GROQ_API_KEY`, `FISH_API_KEY`; in the app set Groq base `https://<worker>/groq`, Fish base `https://<worker>/fish`, and enter `APP_TOKEN` in the key fields.
