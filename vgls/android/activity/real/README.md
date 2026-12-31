# `:vgls:android:activity:real`

> The Android entry Activity and its dependency wiring: splash, edge-to-edge system bars, deep links
> and the Compose root that renders `RemasterAppUi`.

## Contents

- `RemasteredActivity`: a `ComponentActivity` hosting the app. It installs SAGE's shared launch
  theme with `installSplashScreen()` before `super.onCreate`, draws edge-to-edge with themed system
  bars, forwards `onNewIntent` deep links to `NavViewModel.openLink`,
  handles activity events (`LaunchUrl`, `Finish`, `Restart`) and system-UI events (show/hide bars),
  and sets the Compose content with `ProvideVglsRenderers`, `LocalSheetDecoderSource`,
  `LocalMetroViewModelFactory`, `LocalFirstContentReporter` and `RemasterAppUi`. It binds and unbinds
  the `ActivityGraph` across the lifecycle and logs display details in debug.
- `ActivityGraph`: the per-Activity graph interface (the app graph contributes to it).
- `ActivityDependencyInitializer`: sets up the shareable image loader and reports the app version on
  startup.
- Manifest entry for the Activity, whose window theme comes from `apps/android`'s manifest.

Both the main and benchmark variants launch this Activity; `apps/android` provides the graph it binds.

## Module facts

- **Plugins:** `sage.compose.android` + `sage.android` + `sage.di`; **Target:** Android only;
  **Source set:** `src/main` (Kotlin + manifest).
- **Dependencies:** AndroidX activity-compose and core-ktx (SAGE's themes brings core-splashscreen);
  the icons, images, nav,
  scaffold, UI components/theme, strings, PDF API and version modules; legacy `:vgls:common:model`
  consumers via scaffold; SAGE's first-content, UI composables/perf/themes and general settings;
  Metro's ViewModel integrations.
- **Tests:** none in this module; the Activity's manifest config changes are pinned by
  `RemasteredActivityManifestTest` in `:apps:android` and its UI by the specs in `:vgls:common:uitest`.
