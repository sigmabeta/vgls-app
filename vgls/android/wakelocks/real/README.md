# `:vgls:android:wakelocks:real`

> The Android `WakeLockManager`: keeps the screen on with a timed timer, a snackbar action and
> background-safe dispatcher handling.

## Contents

- `WakeLockManagerImpl`: implements `WakeLockManager` and SAGE's `ActionSink`. `bindActivity` attaches
  the current Activity. `keepScreenOn(owner)` makes [owner] the current owner, starts a 10-minute timer
  (`DURATION_SCREEN_ON = 10.minutes`) and sets the window's `FLAG_KEEP_SCREEN_ON`; starting and ending
  the timer emit `ScreenOnTimerStarted` / `ScreenOnTimerEnded`, and expiry shows a snackbar whose
  "Keep Screen On" action restarts the timer for the owner still recorded. `allowScreenOff(owner)`
  does nothing unless [owner] is the current owner; then it drops the owner, clears the flag, cancels
  the timer and emits the disabled reason. Calls from any thread are marshalled onto the main
  dispatcher, where the owner check and every change happen together in call order; only the timer's
  delay runs on computation.

`:vgls:android:wakelocks:di` binds it for the app.

## Module facts

- **Plugins:** `sage.android`; **Target:** Android only; **Source set:** `src/main`.
- **Dependencies:** `api` on `:vgls:common:wakelocks:api`; AndroidX activity, strings, SAGE's appcomm,
  coroutines and UI strings modules.
- **Tests:** `WakeLockManagerImplTest` (4 tests) pins that timer events fire on the main dispatcher
  ten minutes apart, a release after another owner kept neither ends nor cancels the timer, only the
  current owner's release turns the screen off (once), and the snackbar action restarts the timer for
  the owner still recorded.
