# `:features:games/detail:real`

> The Game detail screen: a game's songs and composers, with favourite and offline controls.

## Contents

- `GameDetailViewModel(id: String)` (assisted, Metro-contributed): loads the game, its songs and
  composers, favourite and offline state, and builds the section models (hero, CTA, songs, composers,
  about).
- `State` and `Action`: actions open a song or composer, add/remove a favourite and enable/disable
  offline; state exposes the game, songs, composers and the CTA placeholders.

`:vgls:common:scaffold:real` maps `games/{id}` to this ViewModel.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `jvmTest`.
- **Dependencies:** `api` on analytics, images, list, model, nav, repository, SAGE PDF/UI components,
  URL-info and viewmodel real; implementation on Metro ViewModel support, strings and SAGE DI; tests
  add repository real, testing helpers, coroutine test, test support, settings, debug, time, fake
  analytics and database API.
- **Tests:** `GameDetailViewModelTest` (2 tests) pins error and cancellation handling;
  `GameDetailStateTest` (2 tests) pins the loading CTA placeholders.
