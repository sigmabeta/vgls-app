# `:vgls:common:wakelocks:fake`

> The Metro binding of the no-op `WakeLockManager`, for the desktop.

## Contents

- `WakeLockFakeModule`: a Metro binding container providing SAGE's `NoopWakeLockManager` as
  `WakeLockManager`.

The desktop app's graph and the UI specs include it; Android binds the real one in
`:vgls:android:wakelocks:di`.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `jvmSharedMain`
  (`src/main/java`).
- **Dependencies:** `api` on SAGE's `:common:wakelocks`; SAGE's DI module.
- **Tests:** none in this module.
