# `:vgls:common:telemetry:real`

> `RealCatalogTelemetry`: the catalogue views as **Telemetry** Events of the app's own.

`RealCatalogTelemetryTest` pins the Events' names and attributes. Feature tests build it over SAGE's `FakeTelemetry`.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `:vgls:common:telemetry:api` (`api`).
