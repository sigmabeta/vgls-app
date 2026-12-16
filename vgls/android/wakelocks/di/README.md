# `:vgls:android:wakelocks:di`

> The Metro binding that provides the Android `WakeLockManager`.

## Contents

- `WakeLockModule`: an `AppScope` contribution providing `WakeLockManagerImpl` and exposing it as
  `WakeLockManager` (single instance).

The Android app graph includes this; the desktop and UI-spec graphs use the fake module instead.

## Module facts

- **Plugins:** `sage.android` + `sage.di`; **Target:** Android only; **Source set:** `src/main`.
- **Dependencies:** `api` on `:vgls:common:wakelocks:api` and `:vgls:android:wakelocks:real`;
  SAGE's appcomm, UI strings and coroutines modules.
- **Tests:** none in this module; the implementation's tests are in `:vgls:android:wakelocks:real`.
