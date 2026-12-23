# `:vgls:common:network:fake`

> A deterministic fake VGLS API and Sheet download API for fake-API mode, previews and the UI-spec
> harness.

## Contents

- `FakeVglsApi`: serves catalog, history and statistics responses from a `FakeModelGenerator`,
  keyed by the committed fixture seed so every launch shows the same catalog.
- `FakeSheetDownloadApi`: returns a fake Sheet document for a Song/part/alternate request instead of
  reaching the network.
- `FakeNetworkBindings`: helpers to build the fake API against a generated catalog for tests and
  previews.

It is selected when the debug fake-API flag is on (Android and desktop app graphs) and is used by
`:vgls:common:uitest`'s `TestAppGraph`. The real implementation is in `:vgls:common:network:real`.

## Module facts

- **Plugins:** `sage.kmp` + Kotlin serialization + `metro`; **Targets:** Android + JVM;
  **Source set:** `jvmSharedMain` (`src/main/java`).
- **Dependencies:** `:vgls:common:network:api` (`api`); model, SAGE logging/UI strings/DI, okio, Ktor
  client core and mock engine, kotlinx-serialization-json and coroutines.
- **Tests:** `FakeModelGeneratorTest` (in `src/jvmTest`, as the `jvmSharedMain` generator uses the JVM
  `Random`) checks that generated ids start at 1 and every reference resolves; the fake API is also
  exercised by the UI specs in `:vgls:common:uitest`.
