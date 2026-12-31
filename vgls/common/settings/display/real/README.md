# `:vgls:common:settings:display:real`

> Persisted user display settings: Sheet colour mode, free scrolling in portrait and the legacy
> theme migration.

## Contents

- `vglsGeneralSettingsManager(storage)`: the `GeneralSettingsManager` every app graph provides. It is
  SAGE's `migratedGeneralSettingsManager` with the app's legacy theme key: the first read of the theme
  copies the old `setting.display.theme` choice into the shared `setting.general.theme` when that is
  unset. A value already on the shared key wins, blank included. The shared settings screen owns the
  Theme row.
- `SheetColorManager`: stores `setting.display.sheet_color` (default `LIGHT`) as the name of
  SAGE's `PagePaper` (`LIGHT`, `DARK`, `GENTLE`).
- `SheetScrollManager`: stores `setting.display.sheet_scroll_free_portrait` (default `false`).

Each manager exposes the setting as a `Flow` and writes through SAGE's storage. The shared settings
screen edits the theme, Sheet colours and scroll setting through app-contributed rows,
`AppUiViewModel` reads theme and Sheet colour, and the Viewer reads the scroll setting.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `commonTest`.
- **Dependencies:** SAGE's coroutines, page paper, general settings and storage common modules (`api`).
- **Tests:** `VglsGeneralSettingsTest`, `SheetColorManagerTest` and `SheetScrollManagerTest` pin the
  legacy theme key and values, the Sheet colour's key, stored names and fallback, and the scroll
  setting's default and update propagation.
