# `:features:songs:list:real`

> The paged Song list.

## Contents

- `SongListViewModel` (Metro-contributed): drives a SAGE `PagedWindow<Song>` through a
  `PagedWindowController`, displaying page counts and Sheet previews, and navigating to a song's
  detail route on selection.
- `State` and `Action` on the shared list-screen base.

`:vgls:common:scaffold:real` maps the `songs` route to it and Browse links to it as "Sheets".

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `commonTest`.
- **Dependencies:** `api` on analytics, model, nav, repository, SAGE images/list/PDF/UI components,
  URL-info and viewmodel real; implementation on Metro ViewModel support, strings and SAGE DI; tests
  add repository real, coroutine test, test support, settings, debug and database API.
- **Tests:** `SongListViewModelTest` (5 tests) pins page loading, window growth, failure and
  navigation.
