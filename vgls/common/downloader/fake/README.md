# `:vgls:common:downloader:fake`

> A `SheetDownloader` for fake-API mode that resolves the expected on-disk Sheet path without
> downloading anything.

## Contents

- `FakeSheetDownloader`: looks up the Song by config id, applies the selected part and its fallback
  through `sheetPartApiId`, and returns the storage path for that part/alternate as a `DISK` result.

It is used by the desktop app's and Android app's graphs when the debug fake API is selected, and by
the UI-spec harness, where a controllable PDF fetcher replaces the network path.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `jvmSharedMain`
  (`src/main/java`, `@Inject` class).
- **Dependencies:** `:vgls:common:downloader:api` (`api`); okio, Ktor HTTP client/mock, model,
  repository and URL-info modules, and SAGE's DI module (`implementation`).
- **Tests:** none in this module; the fake is exercised by the UI specs in `:vgls:common:uitest`.
