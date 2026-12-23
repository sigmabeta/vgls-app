# `:vgls:common:telemetry:di`

> The **Telemetry** and crash reporting wiring every VGLS graph shares: the Android and desktop apps', and the UI specs'.

## Contents

- `VglsTelemetryBindings`: the `TelemetryReporter` (service name `vgls-app`), the `TelemetryErrorForwarder` and
  `CatalogTelemetry`. Contributed to every graph that has this module on its compile classpath.
- `TelemetryWithoutAnalyticsBindings`: SAGE's `TelemetryBindings` minus `Analytics`, which Firebase's binding still
  provides. A graph lists it. Temporary: SAGE's container replaces it once Firebase is gone.
- `VglsTelemetryPlatform`: what an app supplies (endpoint, device facts, HTTP engine, queue file).
- `VglsTelemetryLaunch` and `startTelemetry()`: what an app graph extends, and what the app calls as soon as the graph
  exists.

## What a graph supplies

A `VglsTelemetryPlatform`, a `CrashDirectory`, SAGE's `StoredTelemetryConsentBindings` and `CrashBindings` (Android also
`ExitInfoCrashBindings`), and the `Storage`, `AppInfo`, `Hatchet`, dispatchers and app scope the apps bind anyway.

## Firebase

Telemetry runs beside Firebase, and neither gets the other's events: features call `VglsAnalytics` for Firebase and
`Telemetry` or `CatalogTelemetry` for this. Firebase does see the requests: its Performance plugin rewrites the app's
OkHttp calls, so an Android release that includes Firebase reports the address, size and duration of Telemetry's own
requests to Google, though not their contents. That ends when Firebase is removed. Crashlytics installs its crash handler before `Application.onCreate`, so
`startTelemetry()` puts ours over it. Ours writes its file and then runs Crashlytics'.

## Tests

`VglsEventsTest` reads the request a collector receives, and checks that a build without an endpoint or without consent
makes none. Each app's launch test starts its real graph with `:vgls:common:telemetry:fake`.
