# `:vgls:android:analytics:di`

> The Metro binding that provides Firebase-backed `VglsAnalytics` as both the app and SAGE analytics
> interfaces.

## Contents

- `VglsAnalyticsModule`: an `AppScope` contribution providing `VglsFirebaseAnalyticsImpl` as
  `VglsAnalytics` and as SAGE's `Analytics` (single instance).

Only Android builds with Firebase (those with `google-services.json`) include this module; builds
without it use `:vgls:common:analytics:fake`'s no-op binding.

## Module facts

- **Plugins:** `sage.android` + `sage.di`; **Target:** Android only; **Source set:** `src/main`.
- **Dependencies:** `api` on `:vgls:common:analytics:api` and `:vgls:android:analytics:real`
  (so consumers see the interfaces and implementation); kotlinx-coroutines-core and SAGE's
  coroutines module.
- **Tests:** none in this module.
