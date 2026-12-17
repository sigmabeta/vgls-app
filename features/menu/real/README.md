# `:features:menu:real`

> The Settings/Menu screen: display and app settings, update checks, maintenance and debug tools.

## Contents

- `MenuViewModel` (Metro-contributed): combines app info, time, display managers
  (`ThemeManager`, `SheetColorManager`, `SheetScrollManager`), general and debug settings, history and
  user-content helpers, the offline work scheduler and the app version reporter into `State`, and
  handles `Action`.
- Settings actions cover theme mode, Sheet colour mode, keep-screen-on, free scrolling in portrait,
  check-for-updates, clear usage data and clear Sheets, opening the Licenses, Website, IGDB, Privacy
  and What's New links, debug toggles, generating/migrating user content, restarting the app, and
  starting offline downloads/updates.
- `State` exposes every section of the list; `Action` includes navigation and events sent through
  SAGE's `EventDispatcher`.

`:vgls:common:scaffold:real` maps the `menu` route and its top-bar entry point to it.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `api` on appinfo, SAGE list/time/general settings, model, nav, repository,
  offline real, display settings, strings, viewmodel real and SAGE UI components; implementation on
  appcomm API, Metro ViewModel support and SAGE DI.
- **Tests:** none in this module; the menu is exercised by the UI specs and screenshots.
