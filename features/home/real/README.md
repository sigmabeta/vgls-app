# `:features:home:real`

> The Home screen: the ordered, configurable set of catalog and personal modules shown on launch.

## Contents

- `HomeViewModel` (Metro-contributed): loads the home modules and orders them. `HomeModuleProvider`,
  `HomeModuleState`, `HomeModule`, `HomeSectionOrder` (`Arrival` vs `Provider`), `HomePriority` and
  `RandomProvider` (`System`/`Seeded`) describe how modules are collected and ranked; the leading
  module is promoted and late sections are inserted in order.
- The modules: `NotifModule`, `NeverPlayedSong`, `MostSongsGames`, `MostSongsComposers`,
  `RecentSongs`, `MostPlaysTagValues`, `MostPlaysSongs`, `MostPlaysGames`, `MostPlaysComposer` and a
  random `Rng` module. `HomeModuleBindings` declares their order.
- `State` (list sections with loading/error/empty states) and `Action` (open a song/game/composer/tag
  or a notif, refresh).

`:vgls:common:scaffold:real` maps the `home` route to it; `notif` and `offline` feed its notification
module.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain`,
  `jvmSharedMain` (notif module/bindings) and `jvmTest`.
- **Dependencies:** `api` on analytics and viewmodel real; implementation on appcomm real, SAGE
  list/PDF/time/UI components/DI, offline real, repository, strings, nav and notif API; tests add
  repository real, testing helpers, JUnit 4, test support, coroutines and database API.
- **Tests:** `HomeModulesTest` (13 tests), `HomeLateSectionTest` (7 tests) and
  `HomeSectionOrderTest` (4 tests) pin module loading, the leading module, late-section placement and
  every ordering mode; the screen itself is covered by `HomeScreenTest`/`HomeOpeningTopTest` in
  `:vgls:common:uitest`.
