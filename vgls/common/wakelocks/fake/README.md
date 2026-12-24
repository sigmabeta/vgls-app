# `:vgls:common:wakelocks:fake`

> The no-op `WakeLockManager` and its Metro binding for tests, desktop and previews.

## Contents

- `NoopWakeLockManager`: `keepScreenOn(owner)` and `allowScreenOff(owner)` do nothing.
- `WakeLockFakeModule`: a Metro binding container providing `NoopWakeLockManager` as
  `WakeLockManager`.

The UI-spec harness, previews and modules without the Android implementation use this; the desktop
app's graph includes it.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain`
  (`NoopWakeLockManager`) and `jvmSharedMain` (`src/main/java`: the Metro module).
- **Dependencies:** `:vgls:common:wakelocks:api` (`api`); `jvmSharedMain` adds SAGE's DI module.
- **Tests:** none in this module.
