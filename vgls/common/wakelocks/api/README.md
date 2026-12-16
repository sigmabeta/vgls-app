# `:vgls:common:wakelocks:api`

> The contract for keeping the screen on while reading a Sheet.

## Contents

- `WakeLockManager`: `keepScreenOn()` holds the screen awake; `allowScreenOff()` releases it.

The Viewer calls `keepScreenOn` while a Sheet with pages is displayed and releases it on exit;
`:vgls:common:wakelocks:fake` provides the no-op used in tests and desktop; Android's
`:vgls:android:wakelocks:real` implements the real behaviour with a timed snackbar.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** none.
- **Tests:** none in this module.
