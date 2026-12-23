# `:vgls:common:telemetry:api`

> What the app reports in **Telemetry**: its screens, its actions and the catalogue entries opened. Features depend on this.

## Contents

- `CatalogTelemetry`: `song_view`, `game_view` and `composer_view`, with the public id and name of the catalogue entry.
  The only Events that carry a name or an id. Nothing the user made or typed goes through it.
- `VglsTelemetryAction`: the closed list of actions, with `CatalogKind`, `SetlistDetail` and `VglsSetting` for their
  details. A new action is a new entry here, recorded with SAGE's `Telemetry.recordAction` once the change has happened.
- `Telemetry.recordMark`: a favorite or offline mark, recorded only when it was known to be the other way before.
- `VglsTelemetryScreen`: one object per screen. The names are sent, so don't rename them. The Android app's
  `proguard-rules.pro` names this type: without its rules a release sends `VglsTelemetryScreen$Home`.

The screens are recorded in one place, `RemasterAppUi`; no screen or ViewModel reports itself.
[The privacy policy](../../../../PRIVACY.md) lists every field that is sent. Change it with this module.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** SAGE's `:common:telemetry` (`api`).
- **Tests:** in `:vgls:common:telemetry:real` and `:di`.
