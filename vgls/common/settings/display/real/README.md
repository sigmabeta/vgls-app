# `:vgls:common:settings:display:real`

> Persisted user display settings: theme mode, Sheet colour mode and free scrolling in portrait.

## Contents

- `ThemeManager`: stores `setting.display.theme` (default `SYSTEM`) as SAGE's `ThemeMode`.
- `SheetColorManager`: stores `setting.display.sheet_color` (default `LIGHT`) as `SheetColorMode`
  (`LIGHT`, `DARK`, `GENTLE`).
- `SheetScrollManager`: stores `setting.display.sheet_scroll_free_portrait` (default `false`).

Each manager exposes the setting as a `StateFlow` and writes through SAGE's storage. The Menu
feature edits them, `AppUiViewModel` reads theme and Sheet colour, and the Viewer reads the scroll
setting.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `commonTest`.
- **Dependencies:** coroutines, `:vgls:common:model:api` and SAGE's general settings and storage
  common modules (`api`).
- **Tests:** `ThemeManagerTest` and `SheetScrollManagerTest` (3 tests each) pin each setting's
  default, persistence and update propagation.
