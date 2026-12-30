# `:features:home:real`

> The Home screen: the ordered, configurable set of catalog and personal modules shown on launch.

## Contents

- The modules implement SAGE's `HomeModule` (`:common:home-modules`), which also supplies the section
  types and each section's header, scroller, placeholder and error rows. What Home adds to that
  contract stays here:
  - `State` decides which sections show and in what order: nothing after a module that has not reported
    yet, nothing more than one `Priority` below a section that is still loading, and the first section
    shown stays at the top. A module reports `LCE.Uninitialized` when it has nothing to show, which
    hides its section without holding back the ones below it.
  - `HomeSectionOrder` (`Arrival` or `Provider`) orders sections of equal `Priority`.
  - `HomeModuleProvider` holds the modules, each `startedIn` the app scope: collected once, so a
    reopened Home gets the last states at once. The debug delay setting postpones a started module's
    later states by a random time.
  - `asSectionStates` turns a module's sections into states: loading first, then each section, nothing
    to show for a `null` one, or the failure.
- `HomeViewModel` (Metro-contributed) folds the modules' reports into `State`, handles Home's actions
  and passes each on to the modules. `RandomProvider` (`System`/`Seeded`) is the modules' randomness.
- The modules: `NotifModule`, `NeverPlayedSong`, `MostSongsGames`, `MostSongsComposers`,
  `RecentSongs`, `MostPlaysTagValues`, `MostPlaysSongs`, `MostPlaysGames`, `MostPlaysComposer` and a
  random `Rng` module. `HomeModuleBindings` declares their order. Each sets `singleItemAsCard = true`
  and a `loadingItemCount` of 5 (`HOME_LOADING_ITEM_COUNT`) instead of SAGE's defaults, to keep Home's
  existing look: a lone item stays a card in a scroller, and a loading section shows five placeholders.
- `Action`: open a song, game, composer or tag, or a random one.

`:vgls:common:scaffold:real` maps the `home` route to it; `notif` and `offline` feed its notification
module.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain`,
  `jvmSharedMain` (notif module/bindings) and `jvmTest`.
- **Dependencies:** `api` on viewmodel real and SAGE home-modules; implementation on appcomm real, SAGE
  list/PDF/time/UI components/DI, offline real, repository, strings, nav and notif API; tests add
  repository real, testing helpers, JUnit 4, test support, coroutines and database API.
- **Tests:** `HomeModulesTest` and `MostPlaysTagValuesModuleTest` pin what the modules show,
  `HomeSectionStatesTest` how loads and failures are reported, `StartedHomeModuleTest` starting them,
  `HomeLateSectionTest` the leading section and late reports,
  `HomeSectionOrderTest` every ordering mode, and `HomeViewModelTest` that modules hear Home's actions;
  the screen itself is covered by `HomeScreenTest`/`HomeOpeningTopTest` in `:vgls:common:uitest`.
