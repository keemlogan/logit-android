---
name: emulator-check
description: Workflow for building, installing, configuring permissions, setting fake GPS location, taking screenshots, and auditing Logcat for crashes on an Android emulator.
---

# Emulator Check & Verification Workflow

Use this skill to deploy, test, and verify the app on a running Android emulator or physical device.

## Step-by-Step Workflow

1. **Build the Project**:
   Run the build and unit tests:
   ```bash
   ./gradlew assembleDebug testDebugUnitTest
   ```

2. **Install the App**:
   Install the debug APK on the connected emulator/device:
   ```bash
   ./gradlew installDebug
   ```
   Alternatively, use `adb install app/build/outputs/apk/debug/app-build.apk`.

3. **Grant Runtime Permissions**:
   Grant location and notification permissions via `adb`:
   ```bash
   adb shell pm grant com.logit.app android.permission.ACCESS_FINE_LOCATION
   adb shell pm grant com.logit.app android.permission.ACCESS_COARSE_LOCATION
   adb shell pm grant com.logit.app android.permission.POST_NOTIFICATIONS
   ```

4. **Set Fake GPS Location**:
   Set fake GPS coordinates near Gongneung Station, Seoul (approx. Latitude: 37.625, Longitude: 127.072) using `adb emu`:
   ```bash
   adb emu geo fix 127.072 37.625
   ```
   *(Note: `geo fix` takes longitude followed by latitude).*

5. **Take Screenshot**:
   Capture the screen state to verify the UI:
   ```bash
   adb exec-out screencap -p > screenshot.png
   ```
   Or use the built-in `take_screenshot` / `ui_state` tools.

6. **Audit Logcat for Crashes**:
   Inspect Logcat logs to ensure there are no unhandled exceptions, ANRs, or crashes:
   ```bash
   adb logcat -d *:E
   ```
   Or filter by application ID `com.logit.app`:
   ```bash
   adb logcat -d --pid=$(adb shell pidof com.logit.app)
   ```
