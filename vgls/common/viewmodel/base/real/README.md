# `:vgls:common:viewmodel:base:real`

> `VglsViewModel`, the base for screens that are not lists: state flow, events, analytics, back
> handling and background work.

## Contents

- `VglsViewModel<StateType : SageState>`: implements lifecycle `ViewModel`, SAGE's `ActionSink` and
  `EventSink`. Exposes `uiState: StateFlow<StateType>` backed by a `MutableStateFlow`. Events are
  emitted on a replay-0 `MutableSharedFlow` (so a late collector does not see old events) and
  forwarded through an unconfined dispatcher to SAGE's `EventDispatcher`.
- Helpers: `sendAction`/`sendEvent` on the main dispatcher, `updateState`, `mapList`,
  `runInBackground` with a scheduler, analytics screen logging, and a `DeviceBack` action that
  navigates back. `onCleared` removes the event sink.

Search, the Licenses screen and other non-list screens extend it; `NavViewModel` also uses it.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and `commonTest`.
- **Dependencies:** `api` on lifecycle-viewmodel, SAGE's analytics/coroutines/debug/list/perf,
  `:vgls:common:nav:api` and `:vgls:common:repository:api`; implementation on SAGE's UI components,
  logging, DI and Metro ViewModel support.
- **Tests:** `VglsViewModelEventTest` (3 tests) pins that events are not replayed to a late
  collector, bursts arrive in order, and background emissions reach the main dispatcher.
