# `:vgls:common:offline:real`

> The offline downloader and the upkeep worker that keeps each kept Setlist's Sheets on disk.

## Contents

- `OfflineDownloader`: checks which Songs are marked offline, refreshes the catalog when asked, and
  downloads every part/alternate variant of each offline Song (Vocal falls back to Part C), aborting
  after three consecutive failures and recording an `OfflineUpdateResult`.
- `SetlistUpkeep`: implements `SetlistOfflineKeeper` over the downloader. A planner loop and a worker
  loop wait for the app to be in the foreground and connectivity to allow downloads, retry with
  backoff (scaled by `TimerScale`), collect missing Sheet ids, download them and report progress and
  completion. It handles retained copies when a Song's Sheet changes or parts are removed, and keeps a
  single upkeep run alive per Setlist.

`:vgls:common:offline:di` wires the classes; the Apps start `SetlistUpkeep` on first foreground and
the Android Worker/desktop scheduler trigger periodic checks.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and `jvmTest`.
- **Dependencies:** `:vgls:common:offline:api`, `:vgls:common:downloader:api`,
  `:vgls:common:repository:api`, `:vgls:common:timers:api` and SAGE's logging/time/connectivity/
  coroutines modules.
- **Tests:** `SetlistUpkeepTest` (19 tests) pins foreground and network gating, retry backoff,
  download progress, retained-copy behaviour and Setlist cancellation; the app tests in `:apps:jvm`
  pin the downloader and retention paths.
