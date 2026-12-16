# `:vgls:common:model:api`

> The app's domain model types shared by every feature, repository and storage mapper.

## Contents

- Catalog models: `Song`, `Game`, `Composer`, `ComposerPhoto`, `Part`, `IgdbImages`, `Song.pageCount(...)`,
  vocal filtering helpers.
- User-content and history models: `Favorite`, `Offline`, play counts, `SongHistoryEntry`,
  `SearchHistoryEntry`, `RetainedSheet`, aliases, tag keys/values, relations, `Time`/`TimeType`.
- Setlists: `Setlist`, `SetlistEntry`, `SetlistUpkeep`, `KeptSetlist`.
- Updates and display settings: `AppUpdate` (including the release-notes list), `OfflineJobStatus`,
  `OfflineUpdateResult` (in `jvmSharedMain`) and `SheetColorMode`.
- `FakeModelGenerator` (`jvmSharedMain`): deterministic random catalog/user-content generator used by
  fake APIs, previews, the UI-spec harness and benchmark fixtures.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `jvmSharedMain` (`src/main/java`).
- **Dependencies:** `jvmSharedMain` uses SAGE's `:common:ui:strings` (`api`, for `StringGenerator`)
  and okio (`implementation`).
- **Tests:** none in this module; models are exercised through every consumer's tests.
