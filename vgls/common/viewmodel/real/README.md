# `:vgls:common:viewmodel:real`

> `VglsListViewModel`, the base for every list and paged screen.

## Contents

- `VglsListViewModel<StateType : ListState>`: extends SAGE's `ListViewModel` and implements its
  `EventSink`. It supplies the injected `dispatchers` and `delayManager` that SAGE's base uses to
  build its default scheduler and derivation dispatcher; there is no app-local scheduler wiring.
  The app-specific parts remain: forwarding `uiEvents` to SAGE's `EventDispatcher`, tracking explicit
  foreground state and attaching/detaching the activity sink on `Resume`/`Pause` (emitting
  `ShowUiChrome` on resume), mapping `DeviceBack` to `NavigateBack`, and exposing `showDebug`,
  `internalUiState` and `mapList`.
- `VglsScreenEvents`: the shared event-bus bridge behind `VglsListViewModel` and the Settings screen's
  `MenuViewModel` (which extends SAGE's `SageSettingsViewModel` instead of `VglsListViewModel`). It
  forwards `uiEvents`, handles `Resume`/`Pause` sink registration and `ShowUiChrome`, maps
  `DeviceBack` to `NavigateBack`, and detaches on clear.

Every list, paged-list and detail feature ViewModel builds on `VglsListViewModel`; the Settings screen
builds on `VglsScreenEvents` directly; the UI list module connects the list lifecycle to the screen.

## Module facts

- **Plugins:** `sage.kmp` + `metro` (applied directly because the DI convention plugin targets
  Android); **Targets:** Android + JVM; **Source sets:** `commonMain` and `commonTest`.
- **Dependencies:** `api` on lifecycle-viewmodel, SAGE's list and debug; implementation on SAGE's UI
  components and DI modules.
- **Tests:** `VglsListViewModelTest` (11 tests) pins resume/pause chrome, that the title is not sent,
  no event replay, typed events, back navigation, ordering and main-dispatcher emissions; the menu
  module's `MenuViewModelTest` covers the same bridge from the settings screen's ViewModel.
