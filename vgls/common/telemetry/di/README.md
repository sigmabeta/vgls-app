# `:vgls:common:telemetry:di`

> The **Telemetry** and crash reporting wiring every VGLS graph shares: the Android and desktop apps', and the UI specs'.

## Contents

- `VglsTelemetryBindings`: the `TelemetryReporter` (service name `vgls-app`), the `TelemetryErrorForwarder` and
  `CatalogTelemetry`. Contributed to every graph that has this module on its compile classpath.
- `VglsTelemetryPlatform`: what an app supplies (endpoint, device facts, HTTP engine, queue file).
- `VglsTelemetryLaunch` and `startTelemetry()`: what an app graph extends, and what the app calls as soon as the graph
  exists.

## What a graph supplies

A `VglsTelemetryPlatform`, a `CrashDirectory`, SAGE's `TelemetryBindings`, `StoredTelemetryConsentBindings` and `CrashBindings` (Android also
`ExitInfoCrashBindings`), and the `Storage`, `AppInfo`, `Hatchet`, dispatchers and app scope the apps bind anyway.

## SAGE's `Analytics`

`TelemetryBindings` also binds SAGE's `Analytics`, which sends only errors, as `error` Events with the operation's name and
never the message. The app itself doesn't log to it. SAGE's code does, and one operation reaches Telemetry that way:
`ImageLoading`, from Coil's logger on Android.

## Tests

`VglsEventsTest` reads the request a collector receives, and checks that a build without an endpoint or without consent
makes none. Each app's launch test starts its real graph with `:vgls:common:telemetry:fake`.
