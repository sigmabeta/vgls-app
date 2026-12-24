# `:features:viewer:real`

> The Sheet viewer: single-Sheet and Setlist reading, page turning, prefetching, chrome timers and
> wake-lock handling.

## Contents

- `ViewerViewModel` (Metro-contributed, with factory helpers `viewerViewModel` / `setlistReaderViewModel`
  for assisted arguments): runs both the single-Sheet and Setlist reader modes. It follows Setlist
  entries and alternate-Sheet settings, updates off-screen Sheets ahead of time, records play history
  with a timer, starts/hides the chrome after a `TimerScale`-scaled timeout, stops its timers once the
  viewer is no longer the top screen, holds the wake lock with its own owner token while shown and
  records a skipped Setlist Sheet in Telemetry. `ViewerArgs` carries the input.
- Viewer state/types: `ViewerState`, `ViewerSheet`, `SetlistCursor`, `SheetsOnScreen`,
  `PreviewStrip`, `PaperDecoder` (maps the chosen Sheet colour mode to ink/paper colours),
  `TurnButton`, `ViewerTags`. `Action`s cover page turns, retry/skip on error, chrome toggles and
  Setlist navigation.
- `ViewerScreen`: the Compose screen — page strip, turn buttons, error state with Retry/Skip,
  keyboard shortcuts (R/S), accessibility labels, the Setlist strip, end-of-Setlist state and the
  lyrics warning.

`:vgls:common:scaffold:real` maps `songs/viewer`, `songs/viewer/setlist` and the Setlists reader to
this module; the Android and desktop entry points supply the PDF decoder and wakelock manager.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `metro` + Compose Multiplatform; **Targets:**
  Android + JVM; **Source sets:** `commonMain` and `jvmTest`.
- **Dependencies:** `api` on lifecycle-runtime-compose, wakelocks API and nav;
  implementation on PDF API, downloader API, UI components API, SAGE
  composables/list-screens/PDF/page-strip/UI icons/logging/DI, viewmodel base real, repository,
  bitmaps, appcomm, theme, strings, display settings, images API, timers, immutable collections,
  Metro ViewModel integrations; tests add repository real, testing helpers, test support and time.
- **Tests:** ten `jvmTest` classes pin the behaviour — `PaperDecoderTest` (4),
  `SetlistCursorTest` (7), `SetlistStripRestoreTest` (1), `SheetsOnScreenTest` (6),
  `ViewerChromeTimerTest` (7), `ViewerEventSinkTest` (1), `ViewerScreenOnTest` (4),
  `ViewerSheetTest` (1), `ViewerStateSheetTest` (5) and `ViewerViewModelTelemetryTest` (2); the
  full screen is covered by the UI spec in `:vgls:common:uitest`.
