# `:features:viewer:real`

> The Sheet viewer: single-Sheet and Setlist reading, page turning, updates and play history, under
> SAGE's viewer controls.

## Contents

- `ViewerViewModel` (Metro-contributed, with factory helpers `viewerViewModel` / `setlistReaderViewModel`
  for assisted arguments): runs both the single-Sheet and Setlist reader modes. It follows Setlist
  entries and alternate-Sheet settings, updates off-screen Sheets ahead of time, records play history
  with a timer while it is the top screen, and records a skipped Setlist Sheet in Telemetry.
  `ViewerArgs` carries the input.
- Viewer state/types: `ViewerState`, `ViewerSheet`, `SetlistCursor` (a Setlist's entries over SAGE's
  `DocumentListPlace`, which keeps the place and what was skipped), `SheetsOnScreen`,
  `PreviewStrip` (what previews and screenshots draw, with SAGE's `TurnButton`), `ViewerTags`.
  `Action`s cover the Focused page, Skip and Setlist navigation.
- The controls are SAGE's (`:common:ui:viewer-controls`): `ViewerControls`, held by the view model,
  decides when the app bars and Turn buttons hide and when the screen is kept on, on
  `TimerScale`-scaled timers, and stops once the viewer is no longer the top screen. The strips, Turn
  buttons, keys and error page are its composables. The Sheet's paper is SAGE's too
  (`:common:ui:page-paper`).
- `ViewerScreen`: the Compose screen — SAGE's viewer strips over the Sheets, end-of-Setlist state and the
  lyrics warning. A Setlist is SAGE's `ViewerDocumentList`, which has Retry and Skip, their R/S keys and
  accessibility actions.

`:vgls:common:scaffold:real` maps `songs/viewer`, `songs/viewer/setlist` and the Setlists reader to
this module; the Android and desktop entry points supply the PDF decoder and wakelock manager.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `metro`; **Targets:**
  Android + JVM; **Source sets:** `commonMain` and `jvmTest`.
- **Dependencies:** `api` on lifecycle-runtime-compose, SAGE's wakelocks and nav;
  implementation on PDF API, downloader API, UI components API, SAGE
  composables/list-screens/PDF/page-strip/viewer-controls/page-paper/UI icons/logging/DI,
  viewmodel base real, repository, bitmaps, appcomm, strings, display settings, images API, timers,
  immutable collections, Metro ViewModel integrations; tests add repository real, testing helpers, test support and time.
- **Tests:** nine `jvmTest` classes pin the behaviour — `SetlistCursorTest` (6),
  `SetlistStripRestoreTest` (1), `SheetsOnScreenTest` (6),
  `ViewerChromeTimerTest` (7), `ViewerEventSinkTest` (1), `ViewerScreenOnTest` (4),
  `ViewerSheetTest` (1), `ViewerStateSheetTest` (5) and `ViewerViewModelTelemetryTest` (2); the
  full screen is covered by the UI spec in `:vgls:common:uitest`.
