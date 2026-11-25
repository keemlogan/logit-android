---
name: logit-design
description: Checklist and design standards for any UI change in the Logit Android project. Enforces colors from colors.xml, exact key button rules, typography styles, 16dp margins, element ordering from DESIGN.md, and visual verification against prototype links.
---

# Logit Design Checklist & Guidelines

Use this skill when implementing or modifying any UI component or screen in the Logit Android project to ensure strict adherence to design specifications.

## Mandatory Checklist for UI Changes

1. **Colors**:
   - Use only colors defined in `colors.xml` (e.g., `@color/navy`, `@color/amber`, `@color/light`, `@color/white`, etc.).
   - **Never use raw hex codes** in layout XML files.

2. **Key Buttons**:
   - Exactly **one amber key button per screen** (`style="@style/Widget.Logit.Button.Key"`).

3. **Text & Color Contrast**:
   - **No amber text anywhere**.
   - Text on amber background must be **navy**.
   - Never use amber text on a light background.
   - Amber elements on a light background or map must get a **navy outline**.

4. **Typography & Styling**:
   - Reuse existing `Widget.Logit.*` and `TextAppearance.Logit.*` styles defined in `themes.xml`. Do not define new sizes or custom text appearance attributes.

5. **Spacing & Dimensions**:
   - **16dp side margins** across standard screens and containers.
   - **10dp corner radius** for chips (`Widget.Logit.Chip`).
   - **16dp corner radius** for pill chips (`Widget.Logit.Chip.Pill`).
   - **16dp corner/padding radius** for bottom sheets and panels.

6. **Layout & Order**:
   - Follow `DESIGN.md` element lists and order for each screen precisely.

7. **Prohibitions**:
   - **Never use Jetpack Compose**. All screens and components must be implemented using Android Views, XML layouts, and ViewBinding.

8. **Verification**:
   - After implementing changes, take a screenshot of the emulator (using `take_screenshot` or `adb exec-out screencap -p`) and visually compare it with the prototype screen link specified in `DESIGN.md` (e.g., `https://logit-jet.vercel.app/?s=...`).
