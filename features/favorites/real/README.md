# `:features:favorites:real`

> The Favorites screen: the musician's favourite songs, games and composers.

## Contents

- `FavoritesViewModel` (Metro-contributed): collects favourite songs, games and composers from the
  repositories as LCE state, builds the sections (empty, loading, error or grouped lists) and
  navigates to the matching detail screen on selection.
- `State` and `Action` on the shared list-screen base.

`:vgls:common:scaffold:real` maps the `favorites` tab/route to it; on compact windows Browse links to
it instead of the rail.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `jvmTest`.
- **Dependencies:** `api` on analytics, model, nav, repository, SAGE list/PDF/UI components and
  viewmodel real; implementation on Metro ViewModel support, strings and SAGE DI; tests add repository
  real, testing helpers, coroutine test, test support, settings, debug, time, fake analytics and
  database API.
- **Tests:** `FavoritesViewModelTest` (2 tests) pins that a load failure shows an error and
  cancellation is not an error.
