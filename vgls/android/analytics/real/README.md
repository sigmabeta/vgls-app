# `:vgls:android:analytics:real`

> The Firebase implementation of `VglsAnalytics`, adding the app's custom event logging and
> background-thread logging.

## Contents

- `VglsFirebaseAnalyticsImpl`: extends SAGE's `FirebaseAnalyticsImpl`, overriding
  `logEventInBackground(name, params)` and the app's screen/action/error events. It packs each
  `VglsAnalyticsScreen` and typed event (game/composer/song/random views, Setlist actions) into
  Firebase `Bundle` parameters and logs them off the main thread.

`:vgls:android:analytics:di` binds it; `:apps:android` includes both only when Firebase is enabled.

## Module facts

- **Plugins:** `sage.android`; **Target:** Android only; **Source set:** `src/main`.
- **Dependencies:** `api` on `:vgls:common:analytics:api` and SAGE's Android analytics module;
  Firebase BOM and analytics (`api`, because SAGE keeps Firebase `implementation`); coroutines.
- **Tests:** none in this module; the recording fake in `:vgls:common:analytics:fake` pins the event
  contract used by feature tests.
