# `:vgls:common:licenses:real`

> The Licenses screen: a ViewModel and a platform screen that shows the app's open-source licenses.

## Contents

- `LicenseViewModel` (Metro-contributed, screen identifier `AnalyticsScreen.LICENSE`), `State` and
  `Action`, holding the license page URL (`file:///android_asset/open_source_licenses.html`).
- `LicenseScreen`, an `expect` composable: Android renders the asset in a WebView and shows SAGE's
  error indicator if it fails to load; desktop renders an `EmptyListIndicator` explaining licenses
  are not viewable there yet.

The shell maps the `licenses` route to this screen (`:vgls:common:scaffold:real`).

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:**
  `commonMain`, `androidMain` and `jvmMain`.
- **Dependencies:** `commonMain` uses lifecycle-runtime-compose, SAGE appcomm/UI/list/VM modules,
  `:vgls:common:nav:api` (routes), `:vgls:common:ui:components:api` and `:vgls:common:strings:api`;
  `androidMain` adds the Android WebView library.
- **Tests:** none in this module; the route is reachable from Settings.
