# `:vgls:android:ui:previews:real`

> Compose previews and Paparazzi screenshot tests for every app screen.

## Contents

- `src/main/java`: `ScreenPreview` / `ListScreenPreview` scaffold composables, per-screen preview
  fixtures for Browse, Home, Menu, Search, the Viewer, the detail screens, lists, the parts picker
  and the collage, and `VglsPreviewStrings.kt` (`rememberVglsStringProvider()` over SAGE's
  `rememberPreviewStringProvider`); a bundled test PDF (`Xenoblade Chronicles 3 - Chain Attack.pdf`)
  stands in for a real Sheet.
- `src/test/java`: 21 `*Screenshots.kt` classes (46 `@Test` methods) rendering those fixtures with
  the screenshot harness and storing 554 snapshot PNGs under `src/test/snapshots/images`.
- Strings and fonts for the screenshots come from the module's resources and the harness.

Paparazzi checks run on the JVM without a device; changed snapshots are reviewed as images rather
than re-recorded. The module is a test-only leaf: nothing in production depends on it.

## Module facts

- **Plugins:** `ksp` + `sage.screenshot`; **Target:** Android only; **Source sets:** `src/main` and
  `src/test`.
- **Dependencies:** the `features:all:di` aggregator (so every ViewModel is on the classpath),
  topbar, model, kotlinx-datetime, bitmaps/images/pdf, images, model, scaffold, UI
  components/theme/components, strings, icons, SAGE's list-screens/nav-scaffold/components/perf/
  composables and screenshot harness; KSP generates the screenshot harness wiring.
- **Tests:** the 21 screenshot classes in `src/test/java` cover the screens and rendered states;
  snapshots live in `src/test/snapshots/images`.
