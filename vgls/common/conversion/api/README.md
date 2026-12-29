# `:vgls:common:conversion:api`

> Conversion contracts and pure mappers between the app's model types, storage entities and network DTOs.

## Contents

- `Converter<ModelType, EntityType>` with `toEntity()`/`toModel()` and list/flow helper extensions
  (`mapListTo`, `mapListNotNullTo`).
- `src/main/java` (`jvmSharedMain`): `FromNetwork.kt` maps `VglsApiGame`, `ApiSong` and `ApiComposer`
  to `Game`, `Song` and `Composer`, taking the device-side fields (play counts, favorites, offline
  flags, timestamps) as arguments.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `jvmSharedMain` (`src/main/java`).
- **Dependencies:** `commonMain` has `:vgls:common:model:api` (`api`) and SAGE's coroutines
  (`implementation`); `jvmSharedMain` adds `:vgls:common:network:api` (`implementation`).
- **Tests:** none in this module; the mappers are exercised through `:vgls:common:conversion:real` and
  the repository/app persistence tests.
