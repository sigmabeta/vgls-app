# `:vgls:common:database:api`

> The storage interfaces repositories and shared code read and write the catalog and the musician's
> content through, without knowing they are Room DAOs.

## Contents

- `TransactionRunner` for running work in a transaction.
- `DataSource<ModelType>` and the catalog DAO contracts: `ComposerDataSource`, `GameDataSource`,
  `SongDataSource`, `TagKeyDataSource`, `TagValueDataSource`, the alias sources,
  `DbStatisticsDataSource` and `OfflineUpdateDataSource`.
- User-content source contracts: alternate setting, play counts for songs/games/composers (and the
  tag value counts older versions stored, which can only be cleared), song history, search history,
  favorites, offline marks, offline update results, Setlists and Setlist upkeep, retained Sheets, and
  pending Sheet changes.

`:vgls:common:repository:real` and `:vgls:common:conversion:real` depend only on these interfaces;
`:vgls:common:database:di` binds the Room implementations.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** SAGE's `:common:coroutines` (`api`) for flows and `:vgls:common:model:api`
  (`api`) for the model types.
- **Tests:** none in this module; the behaviour is pinned by `:apps:jvm`'s persistence, migration and
  retention tests and the repository tests in `:vgls:common:repository:real`.
