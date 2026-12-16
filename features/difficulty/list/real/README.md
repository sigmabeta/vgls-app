# `:features:difficulty/list:real`

> The Difficulty list: the catalog's difficulty tag keys.

## Contents

- `DifficultyListViewModel` (Metro-contributed): loads `tagRepository.getDifficultyTagKeys()` into
  `State` (with loading/error states) and navigates to a Tag's values route on click.
- `State` and `Action` extend the shared list-screen base.

It is reached from Browse; `:vgls:common:scaffold:real` maps the `difficulties` route.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `jvmTest`.
- **Dependencies:** `api` on analytics, images, list, model, nav, repository, URL-info, viewmodel
  real and SAGE UI components; implementation on Metro ViewModel support, strings and SAGE DI; tests
  add repository real, testing helpers, coroutine test, test support, settings, debug, time, fake
  analytics and database API.
- **Tests:** `DifficultyListViewModelTest` (2 tests) pins that a load failure is shown as an error
  and cancellation is not treated as an error.
