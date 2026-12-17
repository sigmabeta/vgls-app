# `:vgls:common:environment:api`

> The app's environments and their base URLs.

## Contents

- `Environment : AppEnvironment`: `PROD`, `SUPER`, `BETA` with the vgleadsheets.com URLs, and `FAKE`
  with no URL (fake-API mode).

App graphs configure SAGE's `EnvironmentManager` with these values; `UrlInfoProvider` reads the
selected environment to build API, image and PDF base URLs.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** SAGE's `:common:settings:environment` (`api`).
- **Tests:** none in this module.
