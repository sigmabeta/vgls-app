# `:vgls:common:nav:real`

> Navigation state, the shell navigation ViewModel and deep-link handling.

## Contents

- `NavViewModel` (Metro-contributed `AppScope` ViewModel): handles `NavigateTo`, `NavigateBack`,
  snackbars, system UI chrome, notifications, the app's `VglsEvent`s, deep links (`openLink` returns
  a typed `VglsRoute` from `DeepLink`, keeps it pending until the navigator attaches, and navigates by
  that typed route without re-encoding it), route reporting, and platform `ActivityEvent`s
  (`LaunchUrl`, `Finish`, `Restart`). It attaches and detaches the shell's navigator while screens
  compose.
- `RoutedScreen` and `ShellRoutes`: how typed VGLS routes map onto the tab shell's screens and tab
  roots (implemented by the scaffold module).
- `NavState`, `SystemUiVisibility`, `ActivityEvent`, and `getYoutubeSearchUrlForQuery` (URL-encoding
  the YouTube search link).

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `metro`; **Targets:** Android + JVM; **Source set:**
  `commonMain`.
- **Dependencies:** `api` on Voyager, SAGE's tab-shell/appinfo, `:vgls:common:nav:api`,
  `:vgls:common:viewmodel:base:real`, `:vgls:common:appcomm:api`; implementation adds Metro's
  ViewModel types, SAGE coroutines/settings/DI/composables, model, notif, repository and strings
  modules.
- **Tests:** `NavViewModelSnackbarTest` pins the shared snackbar duration policy (short for a plain
  message, indefinite when it has an action) and covers a bad route (an unrenderable route id
  shows the unimplemented-screen snackbar naming the id). Route/deep-link parsing is tested in
  `:vgls:common:nav:api` and navigation flows by the UI specs in `:vgls:common:uitest`.
