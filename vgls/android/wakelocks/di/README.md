# `:vgls:android:wakelocks:di`

> The Metro binding that keeps the screen on while a Sheet is read, on Android.

## Contents

- `WakeLockModule`: an `AppScope` contribution providing SAGE's `TimedWakeLockManager` as
  `WakeLockManager`, with the app's snackbar strings, and the `ActivityScreenOnSwitch` it works
  through (one of each). `RemasteredActivity` binds itself to the switch through `ActivityGraph`.

The Android app graph includes this; the desktop graph uses `:vgls:common:wakelocks:fake` instead.

## Module facts

- **Plugins:** `sage.android` + `sage.di`; **Target:** Android only; **Source set:** `src/main`.
- **Dependencies:** `api` on SAGE's `:common:wakelocks`; the strings module; SAGE's appcomm, UI
  strings and coroutines modules.
- **Tests:** none in this module; SAGE's `:common:wakelocks` has the lock's tests.
