# AGENTS.md - Logit Android App Guidelines for Android Studio Agent Mode

@./DESIGN.md

This document outlines the architectural patterns, rules, package structures, and design guidelines for the Logit Android project. All AI agents and developers must adhere to these standards.

## Project Structure & Architecture

- **Package Structure**:
  - `com.logit.app.data`: Data models (`model/`), repositories (`LogRepository.kt`), and sample data (`sample/`).
  - `com.logit.app.log`: Location tracking services (`LocationService.kt`), logging sessions, and geocoding/nearby utilities.
  - `com.logit.app.ui`: User interface components organized by tabs and features (e.g., `explore/`, `common/`).
  - `com.logit.app.util`: Utility functions (`Format.kt`, `Geo.kt`).

- **UI Stack**:
  - XML layouts with **ViewBinding** and **Fragments**.
  - **Strict Prohibition**: **Never use Jetpack Compose** in this project. All screens and components must be implemented using Android Views, XML layouts, and ViewBinding.

- **Dependency Management**:
  - All dependencies and versions must be declared and managed through `gradle/libs.versions.toml` (Version Catalogs).

- **Build & Test Command**:
  - Run the build and unit tests with:
    ```bash
    ./gradlew assembleDebug testDebugUnitTest
    ```

## Rules That Must Not Drift (Team Decisions)

- **Tabs**: The app features exactly four tabs: **Explore**, **Log**, **Feed**, and **Profile**.
- **Reactions**: **No likes anywhere**. **Save** is the only supported reaction across the app.
- **Dates**: **No dates** on Feed or Explore cards.
- **Explore Content**: Only **Public** logs are displayed in Explore.
- **Localization**: Default UI text is English; a Korean translation lives in values-ko/strings.xml. Never hard-code UI text.

## Design Rules

- **Colors**: Use only colors defined in `colors.xml`. **Never use raw hex codes** in layout XML files.
- **Key Buttons**: Exactly **one amber key button per screen** (`style="@style/Widget.Logit.Button.Key"`).
- **Text & Amber Color Contrast**:
  - Never use amber text on a light background.
  - Text on amber background must be **navy**.
  - Amber elements on a light background or map must get a **navy outline**.
- **Route Lines**: All route lines on maps/views must be **navy**.
- **Typography & Styling**:
  - Reuse the existing `Widget.Logit.*` and `TextAppearance.Logit.*` styles defined in `themes.xml` instead of defining new sizes or custom text appearance attributes.
- **Spacing & Dimensions**:
  - **16dp side margins** across standard screens and containers.
  - **10dp corner radius** for chips.
  - **16dp corner/padding radius** for bottom sheets and panels.
- **Layout & Order**:
  - Follow `DESIGN.md` for each screen's precise element order and layout specifications.
- **Design Reference**:
  - The live prototype at [https://logit-jet.vercel.app](https://logit-jet.vercel.app) serves as the primary visual and functional reference.
