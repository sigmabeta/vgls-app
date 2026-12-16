# `:features:tags:list:real`

> The Tags list: the catalog's detail tag keys.

## Contents

- `TagListViewModel` (Metro-contributed): loads `tagRepository.getDetailTagKeys()` into `State`
  (loading, error or list) and navigates to a Tag's values route on click.
- `State` and `Action` on the shared list-screen base.

Reached from Browse; `:vgls:common:scaffold:real` maps the `tags` route.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `jvmTest`.
- **Dependencies:** `api` on analytics, images, list, model, nav, repository, URL-info, viewmodel
  real and SAGE UI components; implementation on Metro ViewModel support, strings and SAGE DI; tests
  add repository real, testing helpers, coroutine test, test support, settings, debug, time, fake
  analytics and database API.
- **Tests:** `TagListViewModelTest` (2 tests) pins that a load failure shows an error and cancellation
  is not treated as an error.
