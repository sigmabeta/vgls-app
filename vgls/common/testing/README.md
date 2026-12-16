# `:vgls:common:testing`

> Small JVM test helpers shared by the app and repository tests.

## Contents

- `OpenFilesFileSystem`: an okio `FileSystem` wrapper that mimics Windows behaviour for tests — moving
  or deleting a path another process holds open fails, and `movesFail` can be toggled. Used by the
  Sheet-retention and store-robustness tests.
- `stub<T>(): T`: a dynamic `Proxy` that returns default values for interface calls, so a test can
  pass a collaborator it never calls.

This is a test-only library with no production code; app and module tests depend on it in their test
source sets.

## Module facts

- **Plugin:** `sage.jvm`; **Target:** JVM-only; **Source set:** `src/main/kotlin`.
- **Dependencies:** okio (`api`).
- **Tests:** none in this module.
