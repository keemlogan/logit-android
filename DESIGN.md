# DESIGN.md - Logit Design System & Architecture Specifications

@./DESIGN.md

## Part 1: Screen Flow and Navigation

### Navigation Architecture
- **Bottom Navigation Bar**: Custom navigation container featuring four main tabs and a central floating/anchored action button:
  1. **Explore**: Browse public logs and trending explorations across countries/regions.
  2. **Log**: The core tracking hub (idle state vs. active tracking session).
  3. **Feed**: Activity stream of logs from followed users and friends.
  4. **Profile**: Personal user dashboard, saved items, and settings.
- **Central Log Button**: Positioned in the middle of the tab bar. When idle, tapping it opens or initiates a new logging session. While recording, it transforms or displays a live recording timer.

### Core User Flows
- **Start**: Tap the central Log button or start button in the Log tab to initialize a GPS tracking session.
- **Add Spot Sheet**: Accessible during active tracking (`sheet_add_spot.xml`). Allows users to drop points of interest, select nearby name suggestion pill chips (16dp corners), add notes, and attach photos.
- **Finish**: Ends the active recording session and transitions the user to the Publish screen.
- **Publish**: Review screen where users add a title, description, and visibility setting (Public/Private) before publishing their log.
- **Log Detail**: Comprehensive view of a published log showing route map, statistics, spots timeline, and the Save reaction button.
- **Profile**: User profile management displaying stats, saved logs, and personal activity history.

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
- `TextAppearance.Logit.NavTitle`: 17sp, medium, navy
- `TextAppearance.Logit.DetailTitle`: 22sp, bold, navy
- `TextAppearance.Logit.PanelTitle`: 20sp, bold, navy
- `TextAppearance.Logit.CardTitle`: 18sp, bold, navy
- `TextAppearance.Logit.SectionTitle`: 17sp, bold, navy
- `TextAppearance.Logit.Body`: 15sp, navy
- `TextAppearance.Logit.Name`: 15sp, medium, navy
- `TextAppearance.Logit.Caption`: 14sp, navy_muted
- `TextAppearance.Logit.Note`: 13sp, navy_muted
- `TextAppearance.Logit.Meta`: 13sp, navy_hint
- `TextAppearance.Logit.StatLabel`: 12sp, navy_muted
- `TextAppearance.Logit.StatValue`: 22sp, medium, tabular figures (`tnum`), navy
- `TextAppearance.Logit.StatValue.Small`: 18sp, medium, tabular figures (`tnum`), navy
- `TextAppearance.Logit.Metric`: 28sp, medium, tabular figures (`tnum`), navy
- `TextAppearance.Logit.FieldLabel`: 13sp, navy_muted
- `TextAppearance.Logit.FieldInput`: 16sp, navy
- `TextAppearance.Logit.TabLabel`: 11sp, navy
- `Logit.SectionLabel`: 12sp, medium, uppercase, 0.04 letter spacing, `navy_hint`, 16dp horizontal padding

### 4. Styles (`Widget.Logit.*`) & Usage
- `Widget.Logit.Chip`: Standard filter chip (32dp min height, 10dp corner radius, 1dp stroke). Used for general filters.
- `Widget.Logit.Chip.Pill`: Pill chip for nearby name suggestions (32dp min height, **16dp corner radius**, 1dp stroke, transparent overlay theme).
- `Widget.Logit.Button.Key`: Key action button (Amber background, navy text, 2dp navy stroke, 12dp rounded corners, 52dp min height). **Strictly one per screen**.
- `Widget.Logit.Button.Key.Round`: Circular key button variant (42dp radius).
- `Widget.Logit.Button.Soft.Round`: Soft round pill button (`navy_soft` fill, navy text/icon, 28dp radius).
- `Widget.Logit.Button.Primary`: Primary action button (Navy fill, white text, 10dp corners, 40dp min height).
- `Widget.Logit.Button.Outlined`: Outlined button (White fill, 1dp line stroke, navy text/icon, 10dp corners).
- `Widget.Logit.Button.Text`: Text button (Custom text color, 16sp).
- `Widget.Logit.Button.Ghost`: Ghost secondary button (`navy_muted` text).
- `Widget.Logit.SegmentButton`: Segmented control button (0dp elevation/stroke, segment background).

### 5. Drawables
- `bg_card`: Layer-list background providing a 1dp `line` color outer border and solid `white` inner fill.
- `bg_label`: Rectangle shape with solid `white` fill, 1.5dp `navy` stroke, and 6dp corner radius.
- `bg_panel`: Rectangle shape with solid `white` fill and 16dp top-left & top-right corner radii for bottom sheets and panels.
- `bg_log_button`: Rectangle shape with solid `navy` fill and 10dp corner radius.

### 6. Icon Style
- Outline style, 24dp standard bounding box size, stroke width 1.75.

---

## Part 3: Screen Element Lists (Top to Bottom)

### 1. Explore
- **Prototype Link**: [https://logit-jet.vercel.app/?s=explore](https://logit-jet.vercel.app/?s=explore)
- **Elements (Top to Bottom)**:
  1. Header with Screen Title ("Explore") and search/globe action
  2. Country / Region horizontal selector chips
  3. Filter bar (Public logs filter)
  4. Ranked Public Log Cards feed (Author info, title, distance, duration, stats, Save reaction, no dates)

### 2. Feed
- **Prototype Link**: [https://logit-jet.vercel.app/?s=feed](https://logit-jet.vercel.app/?s=feed)
- **Elements (Top to Bottom)**:
  1. Header with Screen Title ("Feed")
  2. Activity filter / status banner
  3. Chronological Feed Cards (friend activity, public logs, route preview, Save reaction, no dates)

### 3. Log (Idle)
- **Prototype Link**: [https://logit-jet.vercel.app/?s=log](https://logit-jet.vercel.app/?s=log)
- **Elements (Top to Bottom)**:
  1. Header with Title and compass / settings
  2. Map container view (`map_bg`) showing current location
  3. Quick stats card (0.0 km, 0:00)
  4. Amber Key Button ("Start Log") (`Widget.Logit.Button.Key`)

### 4. Log (Tracking)
- **Prototype Link**: [https://logit-jet.vercel.app/?s=tracking](https://logit-jet.vercel.app/?s=tracking)
- **Elements (Top to Bottom)**:
  1. Live recording indicator banner with pulsing dot and active timer
  2. Interactive RouteView map with navy route lines
  3. Live metrics dashboard (Distance, Duration, Pace, Elevation)
  4. Secondary action buttons (Add Spot, Pause/Resume)
  5. Amber Key Button ("Finish Log") (`Widget.Logit.Button.Key`)

### 5. Add Spot Sheet
- **Prototype Link**: [https://logit-jet.vercel.app/?s=add_spot](https://logit-jet.vercel.app/?s=add_spot)
- **Elements (Top to Bottom)**:
  1. Bottom Sheet Header ("Add Spot" with drag handle)
  2. Nearby Name Suggestion Pill Chips (`Widget.Logit.Chip.Pill` with 16dp corners)
  3. Spot Title / Note input field (`TextAppearance.Logit.FieldInput`)
  4. Category selector chips / buttons
  5. Primary Button ("Save Spot") (`Widget.Logit.Button.Primary`)

### 6. Publish
- **Prototype Link**: [https://logit-jet.vercel.app/?s=publish](https://logit-jet.vercel.app/?s=publish)
- **Elements (Top to Bottom)**:
  1. Screen Title ("Publish Log") & back navigation
  2. Route map preview snapshot & summary stats
  3. Title input field
  4. Description / notes input field
  5. Visibility selector (Public / Private toggle)
  6. Amber Key Button ("Publish") (`Widget.Logit.Button.Key`)

### 7. Log Detail
- **Prototype Link**: [https://logit-jet.vercel.app/?s=detail](https://logit-jet.vercel.app/?s=detail)
- **Elements (Top to Bottom)**:
  1. Header bar with back action & author profile
  2. Route map view with navy route line
  3. Key statistics summary row (Distance, Duration, Pace)
  4. Spots & highlights timeline
  5. Save reaction button & interaction bar (no likes, no dates)

### 8. Profile
- **Prototype Link**: [https://logit-jet.vercel.app/?s=profile](https://logit-jet.vercel.app/?s=profile)
- **Elements (Top to Bottom)**:
  1. User Header (Avatar, name, handle, followers count)
  2. Tab segment selector (My Logs, Saved)
  3. User's Log Cards list (saved items / public logs, no dates)
