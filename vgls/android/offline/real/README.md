# `:vgls:android:offline:real`

> WorkManager-backed scheduling for periodic offline catalog checks and downloads.

## Contents

- `OfflineDownloadWorker`: a `CoroutineWorker` that obtains `OfflineDownloader` and calls `checkAll()`,
  returning success.
- `WorkManagerOfflineWorkScheduler`: implements `OfflineWorkScheduler`. A one-time unique work
  (`offline_download`, `KEEP`) runs when the app asks; a periodic unique work
  (`offline_download_periodic`, `KEEP`) runs every seven days and requires charging and an unmetered
  network.

`:apps:android` binds the scheduler and registers the Worker factory; the offline settings and
viewer use it to run and schedule downloads.

## Module facts

- **Plugin:** `sage.android`; **Target:** Android only; **Source set:** `src/main`.
- **Dependencies:** `:vgls:common:offline:real` and AndroidX WorkManager.
- **Tests:** none in this module; scheduling is exercised through app launches and the offline UI.
