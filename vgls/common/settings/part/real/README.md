# `:vgls:common/settings:part:real`

> The persisted selected part (the musician's instrument).

## Contents

- `SelectedPartManager`: stores the selected `Part` ordinal under `setting.part` and exposes it as a
  `StateFlow<Part>`. With no stored value, or an invalid ordinal, it reads `Part.C`.

The top bar shows the selected part and opens the Parts feature to change it; `UrlInfoProvider`
includes the part in every Sheet URL and the downloader picks each Song's part sheet from it.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** coroutines, `:vgls:common:model:api` and SAGE's storage common module (`api`).
- **Tests:** none in this module; selection is exercised by the Parts feature and UI specs.
