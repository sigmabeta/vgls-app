# `:vgls:common:scaffold:real`

> The app's Compose shell: theme and system UI wiring, the tab shell, route-to-screen mapping and
> `RemasterAppUi`, the root composable both platforms render.

## Contents

- `RemasterAppUi`: applies the app theme, provides the navigation items, system UI and shell, and
  hosts the active route.
- `VglsScreens`: the `VglsScreen` hierarchy and route mapping (`screenForRoute`, `TabRootScreen`,
  `LocalDisplayWidthClass`), turning `Destination` routes into ViewModel-backed screens.
- `VglsTabs`: `VglsTabSpec` (`HOME`, `BROWSE`, `FAVORITES`, `SETLISTS`, `SEARCH`; Favorites and
  Setlists are rail-only), `VglsTabSpec.rememberVglsNavItems/Tabs`, and `VglsShellRoutes`.
- `AppUiViewModel`: holds the theme mode and Sheet colour mode as state flows for the root.
- `SystemUiState` / `SystemUiViewModel`: system-bar visibility events from the shell.

It depends on every feature's `real` module because it is the single place mapping routes to those
screens and ViewModels; only the apps call into it.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `metro`; **Targets:** Android + JVM; **Source set:**
  `commonMain`.
- **Dependencies:** every feature `:real` module (topbar, home, browse, games, composers, songs,
  favorites, setlists, difficulty, tags, menu, updates, offline, parts, search, viewer), the licenses
  and nav `real` modules, UI components/list/theme modules, strings, display settings, viewmodel
  base/real, SAGE's tab shell/voyager/nav scaffold/composables/DI modules and Metro's ViewModel
  integrations.
- **Tests:** none in this module; the shell and every route are covered by the UI specs in
  `:vgls:common:uitest` and the screenshots in `:vgls:android:ui:previews:real`.
