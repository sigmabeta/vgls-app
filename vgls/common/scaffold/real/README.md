# `:vgls:common:scaffold:real`

> The app's Compose shell: theme and system UI wiring, the tab shell, route-to-screen mapping and
> `RemasterAppUi`, the root composable both platforms render.

## Contents

- `RemasterAppUi`: applies the app theme, provides the navigation items, system UI and shell, and
  hosts the active route.
- `VglsScreens`: the `VglsScreen` hierarchy and route mapping (`screenForRoute`, `TabRootScreen`,
  `LocalDisplayWidthClass`), decoding route strings through SAGE's `:common:route-url` codec
  (`VglsRouteCodec`) into typed routes and turning them into ViewModel-backed screens. The `menu`
  route is `MenuScreen`, a `TablessScreen` hosting SAGE's shared settings screen
  (`SageSettingsContent`).
- `VglsTabs`: `VglsTabSpec` (`HOME`, `BROWSE`, `FAVORITES`, `SETLISTS`, `SEARCH`; Favorites and
  Setlists are rail-only), `VglsTabSpec.rememberVglsNavItems/Tabs`, and `VglsShellRoutes`.
- `AppUiViewModel`: holds the shared SAGE theme mode (migrating the legacy display theme once) and
  Sheet colour mode as state flows for the root.
- `SystemUiState` / `SystemUiViewModel`: system-bar visibility events from the shell.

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
- **Tests:** `ScreenForRouteTest` pins `screenForRoute` for every `Destination` (closed set), decoded
  arguments and unknown routes; the shell and every route are also covered by the UI specs in
  `:vgls:common:uitest` and the screenshots in `:vgls:android:ui:previews:real`.
