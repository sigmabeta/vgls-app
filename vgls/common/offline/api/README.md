# `:vgls:common:offline:api`

> The contracts keeping Setlists and their Sheets available offline, and the status model the UI
> reports.

## Contents

- `OfflineWorkScheduler`: schedules the periodic background work that looks for catalog updates.
- `AppForegroundSignal`: tells the offline work whether the app is currently in front (`AlwaysInForeground`
  for platforms without a lifecycle distinction).
- `SetlistOfflineKeeper`: starts keeping a Setlist offline; exposes the current status and whether a
  Setlist is still being kept; allows cancelling.
- `SetlistOfflineStatus`: `NotKept`, and `Kept(phase, paused, downloaded, required, unknownSongs,
  updatePending, missingSongIds)`. `SetlistOfflinePhase` is `WAITING_FOR_CONNECTION`, `DOWNLOADING`,
  `PAUSED`, `DOWNLOADED`, `NOTHING_TO_DOWNLOAD` or `INCOMPLETE`.

The Viewer and Setlists features read the status; `:vgls:common:offline:real` implements the keeper.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** kotlinx-coroutines-core (`api`).
- **Tests:** none in this module; the keeper is covered by `:vgls:common:offline:real`'s tests.
