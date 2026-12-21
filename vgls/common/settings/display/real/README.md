# `:vgls:common:settings:display:real`

> Persisted user display settings: Sheet colour mode, free scrolling in portrait and the legacy
> theme migration.

## Contents

- `ThemeSettingsMigration`: copies the legacy `setting.display.theme` choice into SAGE's shared
  theme setting (`setting.general.theme`) once, when the shared setting is unset. The app reads and
  writes the shared theme through SAGE's `GeneralSettingsManager`; the shared settings screen owns
  the Theme row.
- `SheetColorManager`: stores `setting.display.sheet_color` (default `LIGHT`) as `SheetColorMode`
  (`LIGHT`, `DARK`, `GENTLE`).
- `SheetScrollManager`: stores `setting.display.sheet_scroll_free_portrait` (default `false`).

Each manager exposes the setting as a `Flow` and writes through SAGE's storage. The shared settings
screen edits the theme, Sheet colours and scroll setting through app-contributed rows,
`AppUiViewModel` reads theme and Sheet colour, and the Viewer reads the scroll setting.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `commonTest`.
- **Dependencies:** coroutines, `:vgls:common:model:api` and SAGE's general settings and storage
  common modules (`api`).
- **Tests:** `ThemeSettingsMigrationTest` and `SheetScrollManagerTest` pin the theme migration rule
  and the scroll setting's default and update propagation.
