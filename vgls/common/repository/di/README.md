# `:vgls:common:repository:di`

> The Metro wiring for the repositories: it constructs the `Real*` implementations from
> `:vgls:common:repository:real` and binds each `:vgls:common:repository:api` interface to one.

## Contents

- `RepositoryModule`: a `@BindingContainer` contributed to `AppScope`. Each `@Provides`
  `@SingleIn(AppScope::class)` function returns an `:api` interface (`SongRepository`, `DbUpdater`,
  `UpdateManager`, `SetlistRepository`, `SongHistoryRepository` and the rest) built from its `Real*`
  class. It also provides the implementation-only collaborators those classes need:
  `IgdbCoverUpdater`, `ComposerPhotoUpdater`, and the `SheetRetention`, which is a
  `RetainingSheetRetention` over `KeptSongs` and `SongFileNames`.

Main code injects the interfaces; only this module, the apps and test source sets name the `Real*`
classes.
Both app graphs pick up `RepositoryModule` because the module is on their compile classpath.

## Module facts

- **Plugins:** `sage.kmp` and `metro`; **Targets:** Android and JVM.
- **Source set:** `src/main/java` (JVM-shared), because it binds the JVM-shared implementations and
  the Room-backed `TransactionDao`.
- **Namespace:** `com.vgleadsheets.repository`.
- **Dependencies:**
  - api: `:vgls:common:repository:real` (and through it `:api`), `:vgls:common:appcomm:real` and
    SAGE's appcomm.
  - implementation: the data sources from `:vgls:common:database:real`; the conversion, downloader,
    network, offline and notif `:api` modules; and SAGE's coroutines, storage, time, UI strings,
    analytics and DI.
- **Tests:** none in this module. The bindings are exercised by the app graphs, the apps' JVM tests
  and the UI specs in `:vgls:common:uitest`.
