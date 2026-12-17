# `:vgls:common:conversion:real`

> The production Room-backed data sources and model-to-entity converters.

## Contents

- `AndroidDataSource`, the base class mapping a Room DAO's flows and writes to a model
  `DataSource`.
- Converters for the catalog (`Composer`, `Game`, `Song`, `TagKey`, `TagValue`, aliases), play history
  and counts, search history, favorites, offline marks, alternate settings, update results and
  Setlists.
- Android data sources implementing the `:vgls:common:database:api` contracts over the Room DAOs in
  `:vgls:common:database:real`, including the richer catalog queries (paged lookups, game cover art
  fallbacks, composer metadata photos) and the retention/Setlist storage sources.

The module sits below `:vgls:common:repository:real`; repositories use these interfaces without
depending on Room directly.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `jvmSharedMain`
  (`src/main/java`).
- **Dependencies:** `:vgls:common:conversion:api` (`api`), `:vgls:common:database:real` and
  `:vgls:common:network:api` (`implementation`).
- **Tests:** none in this module; storage round-trips, migrations and retention are pinned by
  `UserContentPersistenceTest`, `CatalogDatabaseMigrationTest`, the `SheetRetention*` tests and the
  feature tests in `:apps:jvm`.
