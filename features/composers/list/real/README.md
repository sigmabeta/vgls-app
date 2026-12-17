# `:features:composers:list:real`

> The paged Composer list.

## Contents

- `ComposerListViewModel` (Metro-contributed): drives a SAGE `PagedWindow<Composer>` through a
  `PagedWindowController` with `DEFAULT_PAGE_SIZE`, exposing the paged state and navigating to a
  composer's detail route on selection.
- `State` and `Action` sit on viewmodel real's `VglsListViewModel` base, so search/sort/chrome and
  back handling match the other lists.

`:vgls:common:scaffold:real` maps the `composers` route to it.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `commonTest`.
- **Dependencies:** `api` on analytics, model, nav, repository, SAGE list/UI components and viewmodel
  real; implementation on Metro ViewModel support, strings and SAGE DI; tests add repository real,
  test support, settings, debug and database API.
- **Tests:** `ComposerListViewModelTest` (5 tests) pins page loading, window growth, failure and
  navigation.
