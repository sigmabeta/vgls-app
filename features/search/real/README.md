# `:features:search:real`

> The Search screen: debounced, grouped catalog search with history and a Compose screen wrapper.

## Contents

- `SearchViewModel` (assisted with a `TextUpdater`, Metro-contributed): uses SAGE's `SearchPipeline`
  with debounce and history timings scaled by `TimerScale`; groups results into songs, games and
  composers; records history only after a settled non-empty query, enforces a minimum query length,
  clears results on clear and navigates to the result's detail route.
- `SearchState`: builds the history (each recent search's remove button names it), empty, error
  and results list items.
- `SearchTelemetryReporter`: records each settled search once in Telemetry, with the number of results and never the text.
- `SearchScreen`: the composable wrapping SAGE's search screen with the app's text field, list and
  empty/error rendering.
- `searchViewModel(...)`: injection helper for the assisted factory; the ViewModel contributes a
  `ManualViewModelAssistedFactory`.

`:vgls:common:scaffold:real` maps the `search` tab/route and supplies the text updater.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `sage.compose.uitest` + `metro`; **Targets:**
  Android + JVM; **Source sets:** `commonMain`, `androidMain` (preview/theme) and `jvmTest` (desktop
  ViewModel tests and the Compose UI spec), mirrored by `androidDeviceTest`.
- **Dependencies:** `api` on lifecycle-runtime-compose; implementation on strings, SAGE
  composables/search screen/search/appcomm/UI icons/DI, UI list API, nav, viewmodel base real,
  repository, PDF real, URL-info real, timers, Metro ViewModel integrations; `androidMain` adds theme
  and preview tooling.
- **Tests:** `SearchTelemetryReporterTest` pins which searches count; `SearchViewModelTest` (7 tests) pins debounce/settle behaviour, history recording, minimum
  query length, clearing and navigation; `SearchStateTest` pins the recent-search remove buttons'
  spoken names; `SearchScreenTest` (4 tests) pins the Compose screen states;
  the same UI spec also runs on an Android device.
