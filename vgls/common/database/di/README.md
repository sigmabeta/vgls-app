# `:vgls:common:database:di`

> Metro bindings for the Room databases and their DAOs.

## Contents

- `DatabaseModule` (`src/main/java`): provides every catalog and user-content DAO from `VglsDatabase`
  and `UserContentDatabase`, plus the transaction runner.
- `AndroidDatabaseModule` (`androidMain`): builds the two Room databases on Android with the
  framework SQLite open helper in debug and Requery in release, and registers the catalog and user
  content migrations plus the legacy destructive-migration list.
- `MockDatabaseModule`: a commented-out in-memory test placeholder; not active.

The desktop app provides the same database types with the bundled SQLite driver in `JvmDatabaseModule`,
so the shared `DatabaseModule` DAO providers work on both platforms.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `jvmSharedMain`
  (`src/main/java`) and `androidMain`.
- **Dependencies:** `:vgls:common:database:real` (`api`), `:vgls:common:database:api` and SAGE's
  `:common:di` (`implementation`); `androidMain` adds support-sqlite and SAGE's `:common:appinfo`.
- **Tests:** none in this module; database creation and migrations are covered by `:apps:jvm`'s
  `CatalogDatabaseMigrationTest` and `UserContentPersistenceTest`.
