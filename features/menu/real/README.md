# `:features:menu:real`

> The Settings screen backed by SAGE's shared settings screen: standard general settings plus the
> app's appearance, data, about and developer contributions.

## Contents

- `MenuViewModel` (Metro-contributed): subclasses SAGE's `SageSettingsViewModel`, observing the app's
  display and debug managers into `State` and handling `Action`. Its rows build through the single
  `menuContributionOf` contribution: Sheet colors and Sheet-viewer toggles in Appearance, the App
  Data section, links and diagnostics in About, and debug toggles/actions in Developer. SAGE owns
  the Theme row, Version/Build date rows, Developer unlock and list-item overlay.
- The Privacy section with the Telemetry switch is SAGE's; the ViewModel passes the caption and the consent. Each changed
  setting is recorded in Telemetry once, with its new value.
- `State` holds the app-specific state rendered into the contributed rows; `Action` carries the
  app's row actions and navigation events forwarded through SAGE's `EventDispatcher`.
- The theme is SAGE's shared theme (`setting.general.theme`), migrated once from the legacy
  `setting.display.theme` key by `vglsGeneralSettingsManager` (`:vgls:common:settings:display:real`).

`:vgls:common:scaffold:real` maps the `menu` route and its top-bar entry point to it as a tabless
screen hosted by `SageSettingsContent`.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `jvmTest`.
- **Dependencies:** `api` on appinfo, SAGE list/time/general settings/UI settings screen, nav,
  repository, offline real, display settings, strings, viewmodel real and SAGE UI components;
  implementation on appcomm API, telemetry API, Metro ViewModel support and SAGE DI.
- **Tests:** `MenuContributionTest` checks the contributed rows, their slots and unique ids;
  `MenuViewModelTest` covers the Privacy row, the recorded setting changes, the event-bus bridge (foreground chrome, back navigation, event
  forwarding) and settings actions; the screen is also exercised by the UI specs and screenshots.
