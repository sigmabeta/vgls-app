# `:vgls:android:wakelocks:real`

> The Android `WakeLockManager`: keeps the screen on with a timed timer, a snackbar action and
> background-safe dispatcher handling.

## Contents

- `WakeLockManagerImpl`: implements `WakeLockManager` and SAGE's `ActionSink`. `bindActivity` attaches
  the current Activity. `keepScreenOn()` starts a 10-minute timer (`DURATION_SCREEN_ON = 10.minutes`)
  and sets the window's `FLAG_KEEP_SCREEN_ON`; starting and ending the timer emit
  `ScreenOnTimerStarted` / `ScreenOnTimerEnded` and show a snackbar whose "Keep Screen On" action
  restarts it. `allowScreenOff()` clears the flag and emits the disabled reason. Calls from any
  thread are marshalled onto the main dispatcher.

`:vgls:android:wakelocks:di` binds it for the app.

## Module facts

- **Plugins:** `sage.android`; **Target:** Android only; **Source set:** `src/main`.
- **Dependencies:** `api` on `:vgls:common:wakelocks:api`; AndroidX activity, strings, SAGE's appcomm,
  coroutines and UI strings modules.
- **Tests:** `WakeLockManagerImplTest` (2 tests) pins that timer events fire on the main dispatcher
  ten minutes apart, and that allowing the screen off from a background thread reaches the sink on
  the main dispatcher.
