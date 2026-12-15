# `:vgls:common:offline:di`

> The offline wiring every VGLS graph shares: the Android and desktop apps' graphs, and the UI specs'.

A Metro binding module (`sage.kmp` + `metro`, code in `src/main/java`, the shared JVM source set). It
holds no logic: two `@ContributesTo(AppScope::class)` binding containers, which aggregate into any
graph that has this module on its compile classpath.

## Contents

- `OfflineBindings`: the Offline marks' `OfflineDownloader`, the verified Sheet store
  (`VerifiedSheetFileStore` over the real file system), and the kept Setlists' `SetlistUpkeep`, also
  bound as `SetlistOfflineKeeper`.
- `SheetFetcherBindings`: the `SheetFetcher` the store downloads through, `NetworkSheetFetcher` over
  the Sheet download API. It is separate so the UI specs' graph can `replaces` it with its own PDF
  server.

## What a graph supplies

- an `AppForegroundSignal` (`:vgls:common:offline:api`): Android's `AppForeground`, which follows the
  Activities; `AlwaysInForeground` on the desktop and in the UI specs. It gates the Setlist upkeep
  and the Sheet retention's background updates;
- a `StorageDirectoryProvider`, where the Sheets are stored;
- a `TimerScale` (`:vgls:common:timers:api`), which production binds to identity and the UI specs bind
  to their scaled instance; the upkeep's retry delay runs through it;
- what the bindings read from the shared repository and SAGE modules (repositories, the Sheet
  retention, dispatchers, the network status, the app scope).

## Dependencies

`:vgls:common:offline:real` (api; the upkeep and downloader), `:vgls:common:downloader:real` (the
store and fetcher), `:vgls:common:repository:api` (the repository interfaces and `UpdateManager`),
`:vgls:common:network:api` (`SheetDownloadApi`), `:vgls:common:timers:api` (`TimerScale`), okio, and
SAGE's connectivity, coroutines, logging, time and DI modules.

## Tests

None of its own: the UI specs (`:vgls:common:uitest`) run on these bindings, and the apps' graphs
compile against them.
