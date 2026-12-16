# `:features:offline:updates:real`

> The Offline updates screen: a history of catalog refresh/download runs and their outcomes.

## Contents

- `OfflineUpdatesViewModel` (Metro-contributed): collects `OfflineUpdateResult`s from the repository,
  sorts them newest first, formats the date and server time with SAGE's `TimeProvider`, and exposes
  loading, empty, error and list state; actions open a song or go back.
- `State` and `Action` on the shared list-screen base.

The Offline updates screen is reached from the Offline content screen; `:vgls:common:scaffold:real`
maps the `offline/updates` route.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `api` on analytics, list, model, nav, repository, strings, SAGE time and UI
  components, and viewmodel real; implementation on Metro ViewModel support and SAGE DI.
- **Tests:** none in this module; the list is covered by the UI specs.
