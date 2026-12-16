# `:vgls:common:conversion:di`

> Metro bindings that provide every entity converter and wire the Room-backed data sources onto the
> database contracts.

## Contents

- `ConverterModule`: `@Provides` factories for each `Converter` (`Composer`, `Game`, `Song`, tags,
  aliases, history, favorites, offline marks, update results, Setlists, alternate settings, …).
- `DataSourceModule`: `@Provides` factories that build each `*AndroidDataSource` from a Room DAO and
  its converter, exposing it as the corresponding `:vgls:common:database:api` interface.

The module is a plain binding container: no logic lives here. App graphs include it so repositories
can depend on the storage interfaces.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `jvmSharedMain`
  (`src/main/java`).
- **Dependencies:** `:vgls:common:conversion:real` (`api`), `:vgls:common:database:api` and
  `:vgls:common:database:real` (`implementation`), and SAGE's `:common:di`.
- **Tests:** none in this module; the graphs' wiring is exercised by app and persistence tests.
