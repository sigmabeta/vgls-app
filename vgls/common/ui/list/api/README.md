# `:vgls:common:ui:list:api`

> The shared list-screen wiring: host lifecycle, list/measure, state collection and reorderable row
> layout.

## Contents

- `ListScreenContent`: given a `VglsListViewModel`, screen name and width class, collects its UI state
  with `collectAsStateWithLifecycle`, forwards host lifecycle/resume/pause to the ViewModel, measures
  the window and picks the layout.
- `ListScreenLayout`: picks SAGE's adaptive list screen or a reorderable screen for rows that are
  draggable/dismissible, with `reorderableItemContent` for drag handles.
- `HostLifecycle`: report the shell host's resume/pause around a list screen.

All list features (songs, composers, games, tags, …) build their screens on this module, so list
state, analytics, chrome and reordering behave identically.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `sage.compose.uitest`; **Targets:** Android + JVM;
  **Source sets:** `commonMain` and `jvmTest`.
- **Dependencies:** `api` on lifecycle-runtime-compose and `:vgls:common:nav:api`; implementation on
  SAGE's perf/list-screens/voyager/composables, UI components, nav-scaffold, strings and
  `:vgls:common:viewmodel:real`.
- **Tests:** `HostLifecycleTest` + `ListScreenLayoutTest` (5 tests) pin list fallback, grid, reorder
  and dismiss layouts and host lifecycle reporting.
