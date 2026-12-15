# `:vgls:common:repository:real`

> The production implementations of the `:vgls:common:repository:api` contracts, over the Room data
> sources, the VGLS and vgm-metadata APIs and the Sheet file store.

## Contents

- One `Real<Name>` class per interface in `:api` (`RealSongRepository`, `RealDbUpdater`,
  `RealUpdateManager`, `RealSetlistRepository`, `RealSongHistoryRepository` and so on), in the same
  package as its interface.
- Implementation-only helpers that stay out of `:api`:
  - `RetainingSheetRetention`, `RetentionBookkeeping`, `KeptSongs`, `PendingSheetChanges`: keep the
    last readable copy of each kept Song's Sheets until its replacement downloads whole.
  - `CatalogFileNames` / `SongFileNames`, `SongLookup`: catalog reads the retention and the Setlist
    repositories need.
  - `IgdbCoverUpdater`, `ComposerPhotoUpdater`: pull Game covers and Composer photos from
    vgm-metadata after a catalog update.
  - `Turns`: runs work one key at a time without a lock.

Features and shared code depend on `:api`, never on this module. `:vgls:common:repository:di`
constructs these classes and binds them to the interfaces; the apps' test rigs and tests that
exercise the production behaviour depend on it directly.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android and JVM.
- **Source sets:** `src/commonMain/kotlin`; `src/main/java` (JVM-shared) for `RealDbUpdater`,
  `RealUpdateManager`, `RealOfflineRepository` and `RealRandomRepository`, which use `java.*` APIs.
- **Namespace:** `com.vgleadsheets.common.repository`.
- **Dependencies:** `:vgls:common:repository:api` and `:vgls:common:model:api` (api), SAGE's general
  settings (api, for `RealUserContentMigrator`); the database, network, downloader, conversion,
  strings and appcomm modules and SAGE's connectivity, logging, time, analytics and storage
  (implementation); `:vgls:common:notif:api` in the JVM-shared source set for `RealUpdateManager`.
- **Tests (`jvmTest`):** the catalog refresh and its Sheet changes (`DbUpdaterTest`), the update
  check (`UpdateManagerTest`), kept Setlists (`SetlistOfflineRepositoryTest`), Setlist default names
  (`UniqueDefaultNameTest`), and the Sheet retention and its helpers (`RetainingSheetRetentionTest`,
  `RetentionBookkeepingTest`, `KeptSongsTest`, `PendingSheetChangesTest`, `TurnsTest`).
