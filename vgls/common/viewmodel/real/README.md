# `:vgls:common:viewmodel:real`

> `VglsListViewModel`, the base for every list and paged screen.

## Contents

- `VglsListViewModel<StateType : ListState>`: extends SAGE's `ListViewModel` and implements its
  `EventSink`. Forwards `uiEvents` to SAGE's `EventDispatcher`, tracks explicit foreground state,
  attaches/detaches the activity sink on `Resume`/`Pause` (emitting `ShowUiChrome` on resume), maps
  `DeviceBack` to `NavigateBack`, and exposes `showDebug`, `internalUiState`, a scheduler,
  `mapList`, and a derivation dispatcher for computing list state off the main thread.

Every list, paged-list and detail feature ViewModel builds on it; the UI list module connects its
lifecycle to the screen.

## Module facts

- **Plugins:** `sage.kmp` + `metro` (applied directly because the DI convention plugin targets
  Android); **Targets:** Android + JVM; **Source sets:** `commonMain` and `commonTest`.
- **Dependencies:** `api` on lifecycle-viewmodel, SAGE's list and debug; implementation on SAGE's UI
  components and DI modules.
- **Tests:** `VglsListViewModelTest` (11 tests) pins resume/pause chrome, that the title is not sent,
  no event replay, typed events, back navigation, ordering and main-dispatcher emissions.
