# `:vgls:android:ui:previews:real`

> Compose previews and Paparazzi screenshot tests for every app screen.

## Contents

- `src/main/java`: `ScreenPreview` / `ListScreenPreview` scaffold composables, per-screen preview
  fixtures for Browse, Home, Menu (SAGE's shared settings screen with the app's contribution),
  Search, the Viewer, the detail screens, lists, the parts picker and the collage, and
  `VglsPreviewStrings.kt` (`rememberVglsStringProvider()` over SAGE's
  `rememberPreviewStringProvider`); a bundled test PDF (`Xenoblade Chronicles 3 - Chain Attack.pdf`)
  stands in for a real Sheet.
- `src/test/java`: 21 `*Screenshots.kt` classes (46 `@Test` methods) rendering those fixtures with
  the screenshot harness and storing 554 snapshot PNGs under `src/test/snapshots/images`.
- Strings and fonts for the screenshots come from the module's resources and the harness.

Paparazzi checks run on the JVM without a device; changed snapshots are reviewed as images rather
than re-recorded. The module is a test-only leaf: nothing in production depends on it.

## Why one shared previews module

The previews already use SAGE's shared screenshot harness (`:testing:screenshot-harness`:
`ScreenshotTest`, `ScreenshotDevices.matrix`, `DevicePreviews`, `ListScreenPreview`, `ScreenPreview`,
`PreviewChrome`, `ChromePadding`). `ScreenPreview.kt` is the app's thin equivalent of the sample's
`core/ui/previews`: it wraps the harness with VGLS's `AppTheme`, string provider, `ProvideVglsRenderers`
and SAGE's `SageTabShellChrome` with the app's own tabs and top bar options (`vglsChrome`), so every
golden shows real app chrome.

Keeping of all screens in this one Android-only leaf, rather than a `:screenshot` module per feature
as in the sample, is intentional: VGLS features are `:real`-only modules already aggregated by
`features:all:di`, and this leaf is the only Paparazzi consumer. Splitting into 21+ screenshot modules
would repeat the `sage.screenshot` plugin/resources/`ScreenshotTest` setup and fragment one golden
suite for no isolation benefit; `AGENTS.md` records the single leaf as the app convention. Goldens
stay in one place (`src/test/snapshots/images`) and must not be re-recorded without review.

## Module facts

- **Plugins:** `ksp` + `sage.screenshot`; **Target:** Android only; **Source sets:** `src/main` and
  `src/test`.
- **Dependencies:** the `features:all:di` aggregator (so every ViewModel is on the classpath),
  model, kotlinx-datetime, bitmaps/images/pdf, images, model, scaffold, UI
  components/theme/components, strings, icons, SAGE's list-screens/nav-scaffold/tab-shell/components/
  perf/composables and screenshot harness; KSP generates the screenshot harness wiring.
- **Tests:** the 21 screenshot classes in `src/test/java` cover the screens and rendered states;
  snapshots live in `src/test/snapshots/images`.
