# `:features:updates:real`

> The What's New screen: the app's release notes.

## Contents

- `UpdatesViewModel` (Metro-contributed): loads the app-update release-notes list (the entries from
  2.3.2 back to 2.0.0, from the model's `AppUpdate`) into `State`, with loading/error states, and
  handles navigation back or to links.
- `State` and `Action` on the shared list-screen base.

The Menu's What's New link opens it; `:vgls:common:scaffold:real` maps the `updates` route.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `api` on analytics, model, nav, repository, strings, SAGE appinfo/list/time/UI
  components and viewmodel real; implementation on Metro ViewModel support and SAGE DI.
- **Tests:** none in this module; the list is covered by the UI specs and screenshots.
