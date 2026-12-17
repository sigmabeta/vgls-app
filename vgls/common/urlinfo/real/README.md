# `:vgls:common:urlinfo:real`

> The provider that combines the selected environment, the selected part and the fake-API flag into
> the current `UrlInfo`.

## Contents

- `UrlInfoProvider`: exposes `urlInfoFlow: StateFlow<UrlInfo>` and `urlInfoFlowLoaded`. It reads
  SAGE's `EnvironmentManager` and `SelectedPartManager`; in fake mode it reports loaded with a part
  id and no URLs, while real environments append `api/app/`, `assets/sheets/png/` and
  `assets/sheets/` to the chosen base URL.

Every module that builds a request URL or on-disk Sheet path depends on this provider.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `api` on `:vgls:common:urlinfo:api`, `:vgls:common:settings:part:real` and SAGE's
  coroutines, general settings and environment settings modules.
- **Tests:** none in this module; URL resolution is exercised through fake-API and UI-spec runs.
