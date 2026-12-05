# Logit

Logit is a travel app where you record your route and the spots you visit on a map, then post it as a log others can explore.

## Tabs & Features

- **Explore**: Browse public logs and lesser-known explorations across countries and regions (lesser-known Logs get 3× the chance to come first). Supports Save and Share (public logs only, as a link).
- **Log**: Core tracking hub. Includes idle state, active tracking with live metrics, Add spot (title, location, type, photo), Finish and Publish (title, caption, tags, visibility), From history (post a past time range from on-device history), and stay notification (after 10 minutes within 100m, "Add a spot?").
- **Feed**: Activity stream of logs from followed users and friends, with recording peek bar.
- **Profile**: Personal user dashboard with stats, bio, Follow, user logs list, and sign out.
- **Log Detail**: Detailed view of a published log with Save and Share (public logs only, as a link).

## Tech Stack

- **Language**: Kotlin
- **UI Stack**: XML Layouts with ViewBinding and Fragments (No Jetpack Compose)
- **Design System**: Material 3 / Custom Logit Theme (`Theme.Logit`)
- **Maps**: Google Maps SDK (`play-services-maps`)
- **Backend & Storage**: Firebase Auth, Firestore, and Storage
- **Local Database**: Room
- **Dependency Management**: Version Catalogs (`gradle/libs.versions.toml`)

## How to Run It

1. **Android Studio**: Open the project folder in Android Studio.
2. **JDK 21**: Ensure JDK 21 is configured for Gradle builds.
3. **Google Services**: `app/google-services.json` is already included in the repo.
4. **Maps API Key**: Create a `secrets.properties` file in the root directory (git-ignored) and add:
   ```properties
   MAPS_API_KEY=your_key_here
   ```
   *Note: `local.defaults.properties` has a placeholder so the build works without a key.*
5. **Run**: Select an Android device or emulator (API 26+) and click Run.

## How to Load Demo GPX

To test and simulate realistic GPS tracking during demos:
- Refer to [docs/demo/DEMO.md](docs/demo/DEMO.md) for full emulator route loading instructions using Extended Controls.
- Alternatively, run the Python helper script:
  ```bash
  python3 tools/gpx/play_gpx.py demo/gpx/campus_loop.gpx --speed 4
  ```

## How to Run Tests

Run unit tests with:
```bash
./gradlew testDebugUnitTest
```

## Changes from the Plan

- Google sign-in was not added (needs an OAuth consent screen and every teammate's debug SHA-1; email sign-in covers the course needs).
- Photos use Firebase Storage instead of Cloudflare R2 (same Firebase project, security rules, no extra worker or keys).
- Debug builds use a 1-minute stay notification for the demo, release builds use 10 minutes.

## Team

- **Joel**: Explore and discovery
- **Hyoungdo**: Recording and location
- **Dohun**: Account, social, and server

## Screenshots & Prototype Links

Screenshots taken on Medium Phone API 35, debug build, test account.

| Screen | File | Prototype Link |
| --- | --- | --- |
| Sign In | [sign_in.png](docs/screens/sign_in.png) | none |
| Explore | [explore.png](docs/screens/explore.png) | [https://logit-jet.vercel.app/?s=explore](https://logit-jet.vercel.app/?s=explore) |
| Feed | [feed.png](docs/screens/feed.png) | [https://logit-jet.vercel.app/?s=feed](https://logit-jet.vercel.app/?s=feed) |
| Log (Idle) | [log_idle.png](docs/screens/log_idle.png) | [https://logit-jet.vercel.app/?s=start](https://logit-jet.vercel.app/?s=start) |
| Log (Tracking) | [log_tracking.png](docs/screens/log_tracking.png) | [https://logit-jet.vercel.app/?s=track](https://logit-jet.vercel.app/?s=track) |
| Add Spot | [add_spot.png](docs/screens/add_spot.png) | [https://logit-jet.vercel.app/?s=addspot](https://logit-jet.vercel.app/?s=addspot) |
| From History | [from_history.png](docs/screens/from_history.png) | [https://logit-jet.vercel.app/?s=history](https://logit-jet.vercel.app/?s=history) |
| Publish | [publish.png](docs/screens/publish.png) | [https://logit-jet.vercel.app/?s=publish](https://logit-jet.vercel.app/?s=publish) |
| Log Detail | [log_detail.png](docs/screens/log_detail.png) | [https://logit-jet.vercel.app/?s=log](https://logit-jet.vercel.app/?s=log) |
| Profile | [profile.png](docs/screens/profile.png) | [https://logit-jet.vercel.app/?s=profile](https://logit-jet.vercel.app/?s=profile) |
