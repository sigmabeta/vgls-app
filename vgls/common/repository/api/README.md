# `:vgls:common:repository:api`

> The repository contracts features and shared code read and write the catalog, the musician's own
> content and the update state through, without knowing how or where any of it is stored.

## Contents

Package `com.vgleadsheets.repository`:

- `SongRepository`, `GameRepository`, `ComposerRepository`, `TagRepository`: the catalog's Songs,
  Games, Composers, Tag Keys and Tag Values, as flows and pages.
- `FavoriteRepository`: the Songs, Games and Composers marked as favorites.
- `OfflineRepository`: the Songs, Games and Composers marked to keep offline, and the offline job
  results. It sits in `src/main/java` (the JVM-shared source set) because `OfflineUpdateResult` does.
- `RandomRepository`: random Songs, Games and Composers, repeatable with a seed.
- `SearchRepository`: name and alias search, and recent searches.
- `SetlistRepository`: every Setlist and its resolved entries as flows, and the edits made to them.
- `SetlistOfflineRepository`: the Setlists kept offline, with their Songs resolved, and the count of
  completed catalog refreshes.
- `DbUpdater`: rewrites the local catalog from the VGLS API and counts completed refreshes.
- `UpdateManager`: decides when to refresh the catalog and reports the server's last update time.

Package `com.vgleadsheets.repository.history`:

- `SongHistoryRepository`: records plays and reads play counts and recent Songs.
- `UserContentGenerator`: debug-only random play history.
- `UserContentMigrator`: moves legacy play counts into the play history.

The interfaces return model types and coroutine `Flow`s / `StateFlow`s only. Data sources, Song
lookup, the clock, Sheet retention and catalog-change signals are implementation concerns of
`:vgls:common:repository:real`, which holds the `Real*` implementations; `:vgls:common:repository:di`
binds each interface to one.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android and JVM; **Source sets:** `src/commonMain/kotlin`, and
  `src/main/java` for `OfflineRepository`.
- **Namespace:** `com.vgleadsheets.repository.api`.
- **Dependencies:** `:vgls:common:model:api` for the model types; SAGE's `:common:coroutines` for
  `Flow` and `StateFlow`.
- **Tests:** none in this module; the behaviour is pinned by `:vgls:common:repository:real`'s tests,
  the feature view-model tests and the apps' persistence and UI tests.
