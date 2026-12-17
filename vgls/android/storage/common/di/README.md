# `:vgls:android:storage:common:di`

> The Android binding for SAGE's general `Storage` over Preferences DataStore.

## Contents

- `StorageModule`: contributes an `AppScope` single `Storage` built as SAGE's `DataStoreStorage`
  over `preferencesDataStore("debug")`. The DataStore is created inside the provider because Metro
  mishandles `DataStore<Preferences>` extension properties across module boundaries.

The app graph includes this so settings managers, notification storage and version reporting share
one storage instance.

## Module facts

- **Plugins:** `sage.android` + `sage.di`; **Target:** Android only; **Source set:** `src/main`.
- **Dependencies:** AndroidX DataStore preferences, SAGE's storage-common, coroutines and logging.
- **Tests:** none in this module; persistence is exercised through the settings and app tests.
