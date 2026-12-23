# `:features:songs:detail:real`

> The Song detail screen: metadata, Sheet preview, favourite/offline/setlist/YouTube actions and
> related links.

## Contents

- `SongDetailViewModel(id: String)` (assisted, Metro-contributed): loads the selected URL info, song,
  composers, game, aliases, tags, favourite and offline state, and alternate-setting state, then
  builds the section models.
- `State` and `Action`: state exposes the Sheet preview, the call-to-action items (favourite,
  offline, add to Setlist, alternate Sheet, YouTube search), composers, game, difficulty, about,
  de-duplicated tag values and the vocal fallback warning. Actions cover opening the thumbnail, tag,
  composer, game or favourites, adding to a Setlist, toggling offline, switching alternate Sheet and
  opening YouTube.

`:vgls:common:scaffold:real` maps `songs/{id}` to this ViewModel.

Opening a song is recorded once in Telemetry as `song_view`, with its public id and name, through `CatalogTelemetry`;
favorite and offline marks say only that it was a song.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `jvmTest`.
- **Dependencies:** `api` on analytics, model, nav, repository, SAGE images/list/PDF/UI components,
  URL-info and viewmodel real; implementation on appcomm API, Metro ViewModel support, strings and
  SAGE DI.
- **Tests:** `SongDetailStateTest` (2 tests) pins the loading call-to-action placeholders; the full
  screen is covered by the UI spec in `:vgls:common:uitest`.
