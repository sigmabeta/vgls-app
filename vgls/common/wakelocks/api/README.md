# `:vgls:common:wakelocks:api`

> The contract for keeping the screen on while reading a Sheet.

## Contents

- `WakeLockManager`: `keepScreenOn(owner)` holds the screen awake for the caller's token;
  `allowScreenOff(owner)` releases it only when the token is still the current owner, so a closing
  screen cannot switch off a lock a newer screen took. Implementations drop the token on release.

The Viewer passes its own token while shown and releases it on exit;
`:vgls:common:wakelocks:fake` provides the no-op used in tests and desktop; Android's
`:vgls:android:wakelocks:real` implements the real behaviour with a timed snackbar.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** none.
- **Tests:** none in this module.
