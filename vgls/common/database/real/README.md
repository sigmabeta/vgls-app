# `:vgls:common:database:real`

> The Room databases, entities, DAOs and migrations for the catalog and the musician's own content.

## Contents

- `VglsDatabase` (the downloaded VGLS catalog: songs, games, composers, tags, aliases, joins, IGDB and
  composer-photo metadata) and `UserContentDatabase` (favorites, offline marks, play counts and
  history, search history, alternate settings, Setlists and upkeep, retained Sheets and pending Sheet
  changes).
- Entities and `RoomDao`/DAO interfaces in `jvmSharedMain` (`src/main/java`), shared by Android and the
  desktop JVM target through Room KMP.
- `Migrations` and `UserContentMigrations` in `androidMain`, using `SupportSQLiteDatabase` for the
  existing on-device databases; `DatabaseVersions` and `UserContentDatabaseVersions` record schema
  versions. KSP runs Room's compiler for both targets.

## Module facts

- **Plugins:** `sage.kmp` + `ksp`; **Targets:** Android + JVM; **Source sets:** `jvmSharedMain`
  (`src/main/java`) and `androidMain`.
- **Dependencies:** `:vgls:common:database:api` (`api`), Room runtime (`api`),
  `:vgls:common:network:api` and support-sqlite (`implementation`); KSP uses `room-compiler` per
  target.
- **Tests:** none in this module; migrations and persistence are covered by `CatalogDatabaseMigrationTest`,
  `UserContentPersistenceTest`, `SheetRetentionPendingChangesTest` and `PendingSheetChangeDataSourceTest`
  in `:apps:jvm`.
