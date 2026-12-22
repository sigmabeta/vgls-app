# `:vgls:common:viewmodel:base:real`

> `VglsViewModel`, the base for screens that are not lists: state flow, events, analytics, back
> handling and background work.

## Contents

- `VglsViewModel<StateType : SageState>`: implements lifecycle `ViewModel`, SAGE's `ActionSink` and
  `EventSink`. Exposes `uiState: StateFlow<StateType>` backed by a `MutableStateFlow`. Events are
  emitted on a replay-0 `MutableSharedFlow` (so a late collector does not see old events) and
  forwarded through an unconfined dispatcher to SAGE's `EventDispatcher`.
- Helpers: `sendAction`/`sendEvent` on the injected main dispatcher, `updateState`, `mapList`,
  `runInBackground` on the injected disk dispatcher with the injected delay manager and
  `viewModelScope`, analytics screen logging, and a `DeviceBack` action that navigates back.
  `onCleared` removes the event sink.

Search, the Licenses screen and other non-list screens extend it; `NavViewModel` also uses it.

## Why this base stays

SAGE has no non-list screen ViewModel base to move onto. Its only screen ViewModel base is
`ListViewModel<StateType : ListState>` in
`sage/common/list/src/commonMain/kotlin/net/sigmabeta/sage/list/ListViewModel.kt`, which owns a
`ListState`, derives a `ListStateActual` list/grid snapshot and renders through SAGE's list
pipeline. The screens here (Search, Viewer, Licenses, TopBar, Nav, SystemUi) own their own
`SageState`-style state flows rather than `ListState` rows, so they cannot extend `ListViewModel`
without forcing non-list screens into the list pipeline. `VglsViewModel` is therefore the app's thin
non-list base until SAGE offers a shared non-list base; `VglsListViewModel` in
`:vgls:common:viewmodel:real` is the list base and uses SAGE `ListViewModel`'s default scheduler
wiring directly.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and `commonTest`.
- **Dependencies:** `api` on lifecycle-viewmodel, SAGE's analytics/coroutines/debug/list/perf,
  `:vgls:common:nav:api` and `:vgls:common:repository:api`; implementation on SAGE's UI components,
  logging, DI and Metro ViewModel support.
- **Tests:** `VglsViewModelEventTest` (3 tests) pins that events are not replayed to a late
  collector, bursts arrive in order, and background emissions reach the main dispatcher.
