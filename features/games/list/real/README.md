# `:features:games/list:real`

> The paged Game list.

## Contents

- `GameListViewModel` (Metro-contributed): drives a SAGE `PagedWindow<Game>` through a
  `PagedWindowController`, exposing the paged state and navigating to a game's detail route on
  selection.
- `State` and `Action` on the shared list-screen base.

`:vgls:common:scaffold:real` maps the `games` route to it.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `commonTest`.
- **Dependencies:** `api` on analytics, model, nav, repository, SAGE list/UI components and viewmodel
  real; implementation on Metro ViewModel support, strings and SAGE DI; tests add repository real,
  coroutine test, test support, settings, debug and database API.
- **Tests:** `GameListViewModelTest` (5 tests) pins page loading, window growth, failure and
  navigation.
