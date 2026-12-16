# `:features:offline:content:real`

> The Offline content screen: everything the musician has marked available offline.

## Contents

- `OfflineContentViewModel` (Metro-contributed): collects offline songs, games and composers as LCE
  state, builds the grouped sections (with loading, error and empty states) and navigates to the
  corresponding detail screens.
- `State` and `Action` on the shared list-screen base.

The Offline screen is reached from Browse; `:vgls:common:scaffold:real` maps the `offline` route.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `api` on analytics, list, model, nav, offline real, repository, SAGE PDF/UI
  components and viewmodel real; implementation on Metro ViewModel support, strings and SAGE DI.
- **Tests:** none in this module; the sections are covered by the UI specs and screenshots.
