# Logit Android App - Demo & Recording Guide

This guide outlines the complete setup, demo mode configuration, and the one-minute shot list for recording or presenting the Logit Android app.

## 1. Emulator Setup
- **Device**: Pixel emulator (e.g., Pixel 6 or Pixel 7 running API 34+).
- **Theme**: Light theme (`Settings` → `Display` → `Dark theme` turned **off**).
- **Location Permission**: Granted (grant fine location permission when prompted by the app, or via `adb shell pm grant com.logit.app android.permission.ACCESS_FINE_LOCATION`).

## 2. Loading and Playing GPX Routes
To simulate realistic GPS walking tracks during the demo:
1. Open the emulator **Extended Controls** panel (click the `...` button on the emulator toolbar).
2. Navigate to **Location** → **Routes**.
3. Click **Load GPX** and select one of the generated GPX files (`demo/gpx/campus_loop.gpx` or `demo/gpx/gongneung_walk.gpx`).
4. Set playback speed to **4× speed**.
5. Click **Play** to start streaming mock GPS coordinates to the app.
*(Alternatively, for headless/windowless emulators or command-line playback without an emulator window, run: `python3 tools/gpx/play_gpx.py demo/gpx/campus_loop.gpx --speed 4`)*

## 3. Demo Mode (Clean Status Bar)
To ensure a pristine status bar (09:41 clock, full battery, no notifications/clutter) for screenshots and video recordings, run the following exact ADB commands:

```bash
# 1. Enable SystemUI demo mode
adb shell settings put global sysui_demo_allowed 1

# 2. Set status bar clock to 09:41
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941

# 3. Set battery to full (100%, unplugged)
adb shell am broadcast -a com.android.systemui.demo -e command battery -e plugged false -e level 100

# 4. Hide notifications
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false

# 5. Show full WiFi / Network signal
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e bars 4
```

*(To exit demo mode, run: `adb shell am broadcast -a com.android.systemui.demo -e command exit`)*

---

## 4. One-Minute Shot List

1. **Explore Tab**: Browse public explorations and hidden gems (lesser-known Logs get 3× the chance to come first), filter with sort & tag chips, and view public log cards.
   - compare with prototype ?s=explore: [https://logit-jet.vercel.app/?s=explore](https://logit-jet.vercel.app/?s=explore)

2. **Log Detail View**: Open a published log to inspect the hero map, author, stats, and saved counts.
   - compare with prototype ?s=log: [https://logit-jet.vercel.app/?s=log](https://logit-jet.vercel.app/?s=log)

3. **Log Tab (Idle / Start)**: Open the central Log tab and tap the round amber Start button to initialize GPS tracking.
   - compare with prototype ?s=start: [https://logit-jet.vercel.app/?s=start](https://logit-jet.vercel.app/?s=start)

4. **Tracking & Route Growth**: Watch the map render the navy route and amber waypoints as the GPX track plays at 4× speed.
   - compare with prototype ?s=track: [https://logit-jet.vercel.app/?s=track](https://logit-jet.vercel.app/?s=track)

5. **Add Spot**: Tap the Add spot button during tracking, select a suggestion pill chip, and attach a photo.
   - compare with prototype ?s=addspot: [https://logit-jet.vercel.app/?s=addspot](https://logit-jet.vercel.app/?s=addspot)

6. **Finish Session**: End the active recording session to transition to the Publish screen.
   - compare with prototype ?s=publish: [https://logit-jet.vercel.app/?s=publish](https://logit-jet.vercel.app/?s=publish)

7. **Publish as Public**: Add a title, caption, and set visibility to Public, then tap Publish.
   - compare with prototype ?s=publish: [https://logit-jet.vercel.app/?s=publish](https://logit-jet.vercel.app/?s=publish)

8. **Feed Stream**: Check the Feed tab to see the newly published log in the activity stream.
   - compare with prototype ?s=feed: [https://logit-jet.vercel.app/?s=feed](https://logit-jet.vercel.app/?s=feed)
