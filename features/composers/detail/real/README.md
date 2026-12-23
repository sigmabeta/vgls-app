# `:features:composers:detail:real`

> The Composer detail screen: a composer's catalogue, photo attribution and favourite/offline
> controls.

## Contents

- `ComposerDetailViewModel(id: String)` (assisted, Metro-contributed): loads the composer, their songs
  and games, favourite and offline state and the section models (hero, call-to-action, games, songs,
  about with photo attribution) through the repositories, and handles actions.
- `State` and `Action`: actions cover opening a song or game, the IGDB photo credit and license links,
  adding/removing a favourite, and enabling/disabling offline; state exposes the title, composer,
  songs, games, favourite and offline flags and the CTA placeholders.
- The ViewModel also records the view, and favorite and offline marks, in Telemetry.

`:vgls:common:scaffold:real` maps `composers/{id}` to this ViewModel; the shared renderers draw the
sections.

Opening a composer is recorded once in Telemetry as `composer_view`, with its public id and name, through `CatalogTelemetry`;
favorite and offline marks say only that it was a composer.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `jvmTest`.
- **Dependencies:** `api` on appcomm, model, nav, repository, URL-info, viewmodel real,
  SAGE list/images/PDF/UI components; implementation on Metro ViewModel support, strings and SAGE DI.
- **Tests:** `ComposerDetailStateTest` (2 tests) pins the loading call-to-action placeholders; the
  screen's layout and interactions are covered by the UI spec in `:vgls:common:uitest`.
