# `:vgls:common:analytics:api`

> VGLS's analytics contract: the app's own event methods and the screen identifiers every feature logs against.

## Contents

- `VglsAnalytics`, extending SAGE's `Analytics`, adds the app-specific events: game, composer, song and
  random-song views, and the Setlist actions (`logSetlistCreate`, `logSetlistAddSong`,
  `logSetlistReorder`, `logSetlistRemoveEntry`, `logSetlistRead`, `logSetlistDownload`,
  `logSetlistDownloadCancel`, `logSetlistDownloadResume`, `logSetlistStopKeeping`, `logSetlistSkip`).
- `VglsAnalyticsScreen`, an `AnalyticsScreenId` enum for the app's screens. Its order is part of the
  analytics, so values are only ever appended, never reordered.

Consumers depend on this module to log through one app-specific interface rather than SAGE's generic
`Analytics`. The implementations are in `:vgls:common:analytics:fake` (no-op and recording) and
`:vgls:android:analytics:di` / `:real` (Firebase).

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** SAGE's `:common:analytics` (`api`) for `Analytics` and `AnalyticsScreenId`.
- **Tests:** none in this module; `:vgls:common:analytics:fake` tests the recording implementation and
  the feature ViewModels' analytics tests use it.
