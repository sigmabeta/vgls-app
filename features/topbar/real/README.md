# `:features:topbar:real`

> The app's top bar: title, part picker and top-bar colours.

## Contents

- `TopBarViewModel` (Metro-contributed): reads the selected part from `SelectedPartManager`,
  exposes `TopBarState` and handles `TopBarAction.Menu` / `TopBarAction.OpenPartPicker`.
- `TopBarParts`: `vglsTopBarColors`, `TopBarTitle` and `PartPickerAction` composables for rendering
  the app bar in the shell's title slot.
- `androidMain`: previews for the top bar.

`:vgls:common:scaffold:real` and the app shell use `TopBarParts` for every screen's title bar.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:**
  `commonMain` and `androidMain` (previews; uses `:vgls:common:ui:theme:api` and preview tooling).
- **Dependencies:** `api` on strings, SAGE UI components and SAGE appcomm; implementation on UI
  components API, SAGE composables, nav, viewmodel base real, part settings, SAGE
  coroutines/analytics/debug/DI and Metro ViewModels.
- **Tests:** none in this module; the top bar is rendered in UI specs and screenshots.
