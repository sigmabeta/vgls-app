# `:features:setlists:real`

> The Setlists index, the Add-to-Setlist picker and the Setlist screen: a musician's named, saved
> running orders.

- **`SetlistsViewModel`** (`SetlistsState`, `SetlistsAction`): the index, reached from Browse and the
  wide navigation rail. It lists every Setlist, most recently updated first, under a **New Setlist**
  action. Each Setlist's row carries a one-line readiness caption, the status alone (Not started
  while nobody keeps it, then Ready, Update pending, Downloading, Waiting for connection, Paused,
  Some Sheets failed, or Blocked with a count). It follows each
  Setlist's offline status and entries, so a row changes as its download does. New Setlist saves an empty Setlist named "Setlist N" (the smallest number no Setlist's name
  already uses) and opens it.
  The same screen and ViewModel are the **Add-to-Setlist picker** (`SetlistsScreen(pendingSongId)`):
  the title becomes "Add to Setlist", and tapping a Setlist appends the pending Song instead of
  opening it. New Setlist then creates a Setlist whose only entry is that Song. Both confirm through
  a snackbar ("Added to <name>") and pop back to the Song.
- **`SetlistViewModel`** (`SetlistState`, `SetlistAction`): one Setlist, by id. It shows the Setlist's
  name as the title and its entries in running order, with each Song's thumbnail and title. An entry
  whose Song left the catalog renders as **Unknown Song** and is not tappable. Tapping a known entry
  opens the reader on it (`songs/viewer/setlist/<setlistId>/<entryId>`), which reads on through the
  Setlist from there; the reader itself lives in `:features:viewer:real`.
  Its **Edit** action swaps in a fixed Done / Rename / Delete header: renaming is an inline field
  (blank while the name is still the untouched auto-default), deleting is an inline confirmation
  that removes the list and goes back, and each entry can be dragged to reorder or swiped away. Every
  edit saves immediately and acts on one entry occurrence; rename and delete replace each other.
  The edit state, its reducer and the edit rows live in `SetlistEditState.kt`, `SetlistEditReducer.kt`
  and `SetlistEditItems.kt`, away from the reading path.
  Above the entries, the **offline section** (`SetlistOfflineSection.kt`, `SetlistOfflineAction`):
  "Not started" and **Download Setlist** until the Setlist is kept offline, then its status for
  playing offline (`SetlistReadiness.kt`: Ready, Update pending, Not started, In progress, Empty, or
  Blocked), with the count of a download under way on its own label-and-value row ("Downloaded",
  "3 of 10") and a Blocked Setlist's Unknown entries by place and missing Songs by title one per
  row, with Cancel or Resume and Stop keeping offline. Readiness
  keeps its rules in `readinessOf(status, entries)`, which the index also uses. It reads and drives
  `SetlistOfflineKeeper`, whose upkeep (`SetlistUpkeep`) runs app-wide but only while the app is open:
  Android starts it when the first Activity is created and downloads only while an Activity is
  started, so a process started for WorkManager or a broadcast reads Setlists (through `KeptSongs`)
  but never writes them; desktop starts it from `main()`. A failed Sheet is retried with a per-Sheet
  backoff while online and in the foreground and stays `INCOMPLETE` while retrying; it is retried at
  once on any change to the plan, connection or foreground.

Both are Metro-contributed assisted ViewModels with a `Factory`; the shell maps `setlists`,
`setlists/<id>` and `setlists/pick/<songId>` to them in `VglsScreens.kt`. Rows use each **entry's**
own id as `dataId`, so a repeated Song stays two distinct rows.

Both record their actions in Telemetry, without any name or id, and a second tap on one button only once:
`setlist_created` (with whether it was made for a Song), `setlist_song_added`, `setlist_reordered`,
`setlist_entry_removed`, `setlist_read` and the four `setlist_download_…` actions of the offline section.

## Plugins and source sets

`sage.kmp` + `metro`. The module's code is all in `commonMain`; the readiness and edit-reducer tests are
in `commonTest`, and the ViewModels' Telemetry tests, which need the coroutine test dispatcher and SAGE's
test support, in `jvmTest`.

## Dependencies

- `:vgls:common:repository:api` for `SetlistRepository`, the user-content storage contract. An entry
  whose Song left the catalog carries no Song; resolving each entry's Song (through a nullable lookup,
  so a vanished Song never throws) is `RealSetlistRepository`'s concern in `:vgls:common:repository:real`.
- `:vgls:common:offline:api` for `SetlistOfflineKeeper`, Download Setlist's status and actions.
- `:vgls:common:nav:api` for the routes, `:vgls:common:strings:api` for the text.
- SAGE's `:common:list`, `:common:ui:components` and `:common:pdf` for the list state, rows and
  thumbnails.

## Tests

The screens are covered by the UI specs in `:vgls:common:uitest` (`SetlistsScreenTest`,
`SetlistEntriesScreenTest`, `SetlistEditScreenTest`, `SetlistDownloadScreenTest`,
`SetlistRetentionScreenTest`); the edit reducer by `SetlistEditReducerTest` and readiness by
`SetlistReadinessTest` and `SetlistReadinessTextTest` (readiness text, offline-section rows and kept
actions) in this module's `commonTest`. In `jvmTest`,
`SetlistsViewModelTelemetryTest` (creating a Setlist, with or without a Song, and adding a Song) and
`SetlistViewModelTelemetryTest` (reading, reordering, removing, and the Download Setlist actions)
check the actions above, over SAGE's `FakeTelemetry` and the
fakes in `SetlistTelemetryTestFixtures.kt`; entry
and offline-request storage, including rename, reorder, removal and delete, by
`UserContentPersistenceTest` in `:apps:jvm`; keeping the last readable Sheets through refreshes
and failed downloads (ADR 0004) by `SheetRetentionTest` in `:apps:jvm`.
