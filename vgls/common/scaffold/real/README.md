# `:vgls:common:scaffold:real`

> The app's Compose shell: theme wiring, the tab shell, route-to-screen mapping and
> `RemasterAppUi`, the root composable both platforms render.

## Contents

- `RemasterAppUi`: applies the app theme, provides the navigation items and shell, and
  hosts the active route.
  It takes the graph's `ScreenViewRecorder` and records every screen shown in Telemetry; nothing else does.
- `Destination.telemetryScreen` (`TelemetryScreens.kt`): the name each destination has in Telemetry, without arguments.
- `VglsScreens`: the `VglsScreen` hierarchy and route mapping (`screenForRoute`, `TabRootScreen`,
  `LocalDisplayWidthClass`), mapping typed routes onto ViewModel-backed screens. Route strings are
  decoded in `:vgls:common:nav:real` (`NavViewModel`) with SAGE's `:common:route-url` codec
  (`VglsRouteCodec`). The `menu` route is `MenuScreen`, a `TablessScreen` hosting SAGE's shared
  settings screen (`SageSettingsContent`).
- `VglsTabs`: `VglsTabSpec` (`HOME`, `BROWSE`, `FAVORITES`, `SETLISTS`, `SEARCH`; Favorites and
  Setlists are rail-only), `VglsTabSpec.rememberVglsNavItems/Tabs`, and `VglsShellRoutes`.
- `AppUiViewModel`: holds the shared SAGE theme mode and Sheet colour mode as state flows for the root.
- The viewer and Setlist reader screens hide the shell's bars, and Android's system bars, with SAGE's
  `ViewerChrome` while `NavState.visibility` is hidden; nothing else hides them.

It depends on every feature's `real` module because it is the single place mapping routes to those
screens and ViewModels; only the apps call into it.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `metro`; **Targets:** Android + JVM; **Source set:**
  `commonMain`.
- **Dependencies:** every feature `:real` module (topbar, home, browse, games, composers, songs,
  favorites, setlists, difficulty, tags, menu, updates, offline, parts, search, viewer), the licenses
  and nav `real` modules, UI components/list/theme modules, strings, display settings, viewmodel
  base/real, SAGE's tab shell/voyager/nav scaffold/composables/settings screen/general settings/DI
  modules and Metro's ViewModel integrations.
- **Tests:** `TelemetryScreensTest` pins each destination's Telemetry name. `ScreenForRouteTest` pins `screenForRoute` for every `Destination` (closed set),
  decoded arguments and a route with no screen; the shell and every route are also covered by the
  UI specs in `:vgls:common:uitest` and the screenshots in `:vgls:android:ui:previews:real`.
