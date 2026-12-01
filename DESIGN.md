# DESIGN.md - Logit Design System & Architecture Specifications

## Part 1: Screen Flow and Navigation

### Navigation Architecture
- **Bottom Navigation Bar**: Custom navigation container featuring four main tabs and a central floating/anchored action button:
  1. **Explore**: Browse public logs and trending explorations across countries/regions.
  2. **Log**: The core tracking hub (idle state vs. active tracking session).
  3. **Feed**: Activity stream of logs from followed users and friends.
  4. **Profile**: Personal user dashboard.
- **Central Log Button**: Positioned in the middle of the tab bar. When idle, tapping it opens or initiates a new logging session. While recording, it transforms or displays a live recording timer and indicator dot.

### Core User Flows
- **Sign In**: Authentication and account creation screen (`activity_sign_in.xml`).
- **Start**: Tap the central Log button or start button in the Log tab to initialize a GPS tracking session.
- **Stay Notification**: While a log is recording, if the user stays within 100 m for 10 minutes (1 minute in debug, `BuildConfig.STAY_MINUTES`), `LocationService` posts one notification on the "stays" channel: "You've been here 10 min. Add a spot?". Tapping it opens Add spot at that place with an empty Title; if the Log was already finished it only opens the Log tab.
- **Add Spot Sheet**: Accessible during active tracking (`sheet_add_spot.xml`). Allows users to drop points of interest, select nearby name suggestion pill chips, add notes, and attach photos.
- **From History**: `fragment_history.xml`. Allows picking a past time range and posting history data stored on the device.
- **Finish**: Ends the active recording session and transitions the user to the Publish screen.
- **Publish**: Review screen (`fragment_publish.xml`) where users add a title, caption, tags, visibility setting (Followers, Friends, Public, Only me), and spots before publishing their log.
- **Log Detail**: Comprehensive view of a published log (`fragment_log_detail.xml`) showing hero map, author row, title, caption, stats, insight box (for own logs), Save button, and spots timeline.
- **Share**: Public logs only, generating shareable links formatted as `https://logit-jet.vercel.app/l/{id}`.
- **Profile**: User profile management (`fragment_profile.xml`) displaying avatar, name and handle, follow status, stats overview (logs, followers, following), bio, follow buttons, and the user's logs list.

---

## Part 2: Design System (Read from Code)

### 1. Theme (`themes.xml`)
- **Base Theme**: `Theme.Logit` (inheriting from `Base.Theme.Logit`, parent `Theme.Material3.Light.NoActionBar`).
- **Color Mappings**:
  - `colorPrimary`: `@color/navy`
  - `colorOnPrimary`: `@color/light`
  - `colorSecondary`: `@color/amber`
  - `colorOnSecondary`: `@color/navy`
  - `android:colorBackground`: `@color/light`
  - `colorSurface`: `@color/white`
  - `colorOnSurface`: `@color/navy`
  - `colorOnSurfaceVariant`: `@color/navy_muted`
  - `colorOutline`: `@color/line`
  - `android:statusBarColor`: `@color/light`
  - `android:windowLightStatusBar`: `true`

### 2. Colors (`colors.xml`) & Roles
- `black` (`#FF000000`): Pure black for high-contrast elements.
- `white` (`#FFFFFF`): Surface background for cards, sheets, panels, and white buttons.
- `navy` (`#1E2A4A`): Primary brand color, main text, key UI accents, primary button fills, and route lines.
- `amber` (`#FFB547`): Secondary brand color and key action highlights (used exclusively for key buttons).
- `light` (`#F5F6FA`): App window and screen background tone.
- `navy_muted` (`#4B5675`): Secondary text, subtitles, captions, and muted icons.
- `navy_soft` (`#E8EBF3`): Soft container backgrounds, secondary pills, and soft button fills.
- `line` (`#DCE0EA`): Borders, card outlines, and dividers.
- `navy_hint` (`#7A839B`): Placeholder text, section header labels, and metadata.
- `map_bg` (`#EEF0F4`): Map container background.
- `navy_overlay` (`#BF1E2A4A`): Semi-transparent backdrop overlay for bottom sheets.
- `radio_off` (`#B9C0D2`): Unselected radio buttons / checkboxes.

### 3. Typography (`TextAppearance.Logit.*`)
- `TextAppearance.Logit.ScreenTitle`: 22sp, bold, navy
- `TextAppearance.Logit.NavTitle`: 17sp, medium (`sans-serif-medium`), navy
- `TextAppearance.Logit.DetailTitle`: 22sp, bold, navy
- `TextAppearance.Logit.PanelTitle`: 20sp, bold, navy
- `TextAppearance.Logit.CardTitle`: 18sp, bold, navy
- `TextAppearance.Logit.SectionTitle`: 17sp, bold, navy
- `TextAppearance.Logit.Body`: 15sp, navy
- `TextAppearance.Logit.Name`: 15sp, medium (`sans-serif-medium`), navy
- `TextAppearance.Logit.Caption`: 14sp, navy_muted
- `TextAppearance.Logit.Note`: 13sp, navy_muted
- `TextAppearance.Logit.Meta`: 13sp, navy_hint
- `TextAppearance.Logit.StatLabel`: 12sp, navy_muted
- `TextAppearance.Logit.StatValue`: 22sp, medium (`sans-serif-medium`), tabular figures (`tnum`), navy
- `TextAppearance.Logit.StatValue.Small`: 18sp, medium (`sans-serif-medium`), tabular figures (`tnum`), navy
- `TextAppearance.Logit.Metric`: 28sp, medium (`sans-serif-medium`), tabular figures (`tnum`), navy
- `TextAppearance.Logit.FieldLabel`: 13sp, navy_muted
- `TextAppearance.Logit.FieldInput`: 16sp, navy
- `TextAppearance.Logit.TabLabel`: 11sp, navy
- `TextAppearance.Logit.InputError`: 13sp, navy
- `Logit.SectionLabel`: 12sp, medium (`sans-serif-medium`), uppercase, 0.04 letter spacing, `navy_hint`, 16dp horizontal padding

### 4. Styles (`Widget.Logit.*`) & Usage
- `Widget.Logit.Chip`: Standard filter chip (32dp min height, 10dp corner radius, 1dp stroke, 14sp). Used for general filters.
- `Widget.Logit.Chip.Pill`: Pill chip for nearby name suggestions (32dp min height, 16dp corner radius, 1dp stroke, 13sp).
- `Widget.Logit.Chip.Soft`: Soft chip (32dp min height, 10dp corner radius, 0dp stroke, 14sp).
- `Widget.Logit.Button.Key`: Key action button (Amber background, navy text, 2dp navy stroke, 12dp rounded corners, 52dp min height, 16sp, bold). **Strictly one per screen**.
- `Widget.Logit.Button.Key.Round`: Circular key button variant (42dp radius).
- `Widget.Logit.Button.Soft.Round`: Soft round pill button (`navy_soft` fill, navy text/icon, 28dp radius, 11sp, bold).
- `Widget.Logit.Button.Primary`: Primary action button (Navy fill, white text, 10dp corners, 40dp min height, 14sp).
- `Widget.Logit.Button.Outlined`: Outlined button (White fill, 1dp line stroke, navy text/icon, 10dp corners, 40dp min height).
- `Widget.Logit.Button.Text`: Text button (Custom text color, 16sp).
- `Widget.Logit.SegmentButton`: Segmented control button (0dp elevation/stroke, segment background, 14sp).
- `Widget.Logit.Button.Ghost`: Ghost secondary button (`navy_muted` text, 16sp).

### 5. Drawables
- `bg_card`: Layer-list background providing a 1dp `line` color outer border and solid `white` inner fill.
- `bg_label`: Rectangle shape with solid `white` fill, 1.5dp `navy` stroke, and 6dp corner radius.
- `bg_panel`: Rectangle shape with solid `white` fill and 16dp top-left & top-right corner radii for bottom sheets and panels.
- `bg_log_button`: Rectangle shape with solid `navy` fill and 10dp corner radius.

### 6. Icon Style
- Outline style, 24dp standard bounding box size, stroke width 1.75.

---

## Part 3: Screen Element Lists (Top to Bottom)

### 1. Sign In
- **Prototype Link**: [https://logit-jet.vercel.app](https://logit-jet.vercel.app)
- **Elements (Top to Bottom)**:
  1. Logo image (`imgLogo`)
  2. App name (`tvAppName`)
  3. Tagline (`tvTagline`)
  4. Email text input layout & edit text (`emailInput`)
  5. Password text input layout & edit text (`passwordInput`)
  6. Key submit button (`btnSubmit`, `Widget.Logit.Button.Key`)
  7. Toggle mode button (`btnToggleMode`, `Widget.Logit.Button.Text`)

### 2. Explore
- **Prototype Link**: [https://logit-jet.vercel.app/?s=explore](https://logit-jet.vercel.app/?s=explore)
- **Elements (Top to Bottom)**:
  1. Logo + "Explore" title
  2. Linear progress indicator (`progressBar`)
  3. Country search field (`country`)
  4. "SORT" section label (`Logit.SectionLabel`)
  5. Sort chips (`sortChips`: Lesser-known first, Latest, Fewest saves, Most saves)
  6. Tag chips (`tagChips`)
  7. Note row with count and Shuffle button (`shuffle`)
  8. Log cards RecyclerView (`list`)

### 3. Feed
- **Prototype Link**: [https://logit-jet.vercel.app/?s=feed](https://logit-jet.vercel.app/?s=feed)
- **Elements (Top to Bottom)**:
  1. Navy peek bar "Logging · time" (`peekBar`, visible while recording)
  2. Logo + "Feed" title
  3. Linear progress indicator (`progressBar`)
  4. Log cards RecyclerView (`list`)

### 4. Log (Idle)
- **Prototype Link**: [https://logit-jet.vercel.app/?s=start](https://logit-jet.vercel.app/?s=start)
- **Elements (Top to Bottom)**:
  1. Full map view (`map`)
  2. Top-left Status pill (`pillStatus` - "GPS ready")
  3. Top-right Feed pill (`pillFeed`)
  4. Bottom panel (`bg_panel`) with:
     - "New log" title
     - Hint row 1 (Route)
     - Hint row 2 (Pin)
     - Round amber Start button (`btnStart`, `Widget.Logit.Button.Key.Round`)
     - "From history" row (`rowFromHistory`)

### 5. Log (Tracking)
- **Prototype Link**: [https://logit-jet.vercel.app/?s=track](https://logit-jet.vercel.app/?s=track)
- **Elements (Top to Bottom)**:
  1. Map with navy route and numbered amber pins
  2. Top-left Status pill (`pillStatus` - "Logging")
  3. Top-right Feed pill (`pillFeed`)
  4. Bottom panel with:
     - Metrics row (Time, Distance, Spots stats)
     - Buttons row: Round amber Add spot button (`btnAddSpot`, `Widget.Logit.Button.Key.Round`) and Soft round Finish button (`btnFinish`, `Widget.Logit.Button.Soft.Round`)

### 6. Add Spot
- **Prototype Link**: [https://logit-jet.vercel.app/?s=addspot](https://logit-jet.vercel.app/?s=addspot)
- **Elements (Top to Bottom)**:
  1. Nav row: Cancel (`btnCancel`), "Add spot" title (`tvSheetTitle`), Add button (`btnAdd`)
  2. Full-width photo preview container (`layoutPhotoPreview`) with remove pill (`btnRemovePhoto`)
  3. Title field with suggestion pill chips (`chipGroupSuggestions`)
  4. Location field with mini map (`mapView`) and amber pin hint (`tvLocationHint`)
  5. "Optional · skip any of these" section label
  6. Type segments (`toggleGroupType`: Eat, Café, Do, Spot)
  7. Photo selection row (Camera tile, Gallery tile, Chosen photo tile, None tile)
  8. One line field / notes (`etNote`)

### 7. From History
- **Prototype Link**: [https://logit-jet.vercel.app](https://logit-jet.vercel.app)
- **Elements (Top to Bottom)**:
  1. Nav row: Back button (`btnBack`), "From history" title
  2. Keep location history switch row (`switchHistory`)
  3. Day field label & Day chip group (`chipGroupDay`)
  4. Time range field label & Start/End time buttons (`btnStartTime`, `btnEndTime`)
  5. Route preview map (`routePreview`, 210dp)
  6. Stats row (Distance · Time · Points)
  7. Title input field (`etTitle`)
  8. Visibility rows (`rowFriends`, `rowFollowers`, `rowPublic`, `rowOnlyMe`)
  9. Pin hint row & Lock hint row
  10. Key Post now button (`btnPostHistory`, `Widget.Logit.Button.Key`)

### 8. Publish
- **Prototype Link**: [https://logit-jet.vercel.app/?s=publish](https://logit-jet.vercel.app/?s=publish)
- **Elements (Top to Bottom)**:
  1. Nav row: Back button (`btnBack`), "Publish log" title, Publish top button (`btnPublishTop`)
  2. Linear progress indicator (`progressBar`)
  3. Route preview map (`routePreview`, 200dp)
  4. Summary stats row (Distance · Time · Spots)
  5. Title field (`etTitle`)
  6. Caption field (`etCaption`)
  7. Tag chips (`chipGroupTags`)
  8. Visibility rows (`rowFriends`, `rowFollowers`, `rowPublic`, `rowOnlyMe`)
  9. Spots list container (`spotsContainer`) & "Add a spot" row (`btnAddSpot`)
  10. Amber "Publish log" button (`btnPublish`, `Widget.Logit.Button.Key`) & "Discard log" ghost button (`btnDiscard`)

### 9. Log Detail
- **Prototype Link**: [https://logit-jet.vercel.app/?s=log](https://logit-jet.vercel.app/?s=log)
- **Elements (Top to Bottom)**:
  1. Hero map container (300dp) with back (`btnBack`) and share (`btnShare`) buttons
  2. Author row (`layoutAuthor`) with avatar (`avatar`), name, and meta
  3. Title (`title`)
  4. Caption (`caption`)
  5. Stats row (Distance · Time · Spots)
  6. Insight box (`insightBox` for own logs) with save count (`tvSaveCount`)
  7. Save button (`btnSave`, `Widget.Logit.Button.Outlined`)
  8. Spots timeline container (`spotsContainer`) or no spots text (`tvNoSpots`)

### 10. Profile
- **Prototype Link**: [https://logit-jet.vercel.app/?s=profile](https://logit-jet.vercel.app/?s=profile)
- **Elements (Top to Bottom)**:
  1. Header row with optional back button (`btnBack`) and username title (`tvUsername`)
  2. Linear progress indicator (`progressBar`)
  3. Avatar (`avatar`) & Stats overview row (`layoutLogs`, `layoutFollowers`, `layoutFollowing`)
  4. Bio section with display name (`tvDisplayName`), follows-you tag (`tvFollowsYouTag`), bio (`tvBio`), and mutual note (`tvMutualNote`)
  5. Button row (`btnEditProfile` / `btnShareProfile` [no-ops on own profile], `btnFollowPrimary`, `btnFollowOutlined`)
  6. Tab strip with grid icon (`ic_grid`) and 1.5dp navy underline
  7. RecyclerView for profile logs (`recyclerLogs`)
  8. Empty view (`tvEmpty`)
  9. Sign out button (`btnSignOut`)
