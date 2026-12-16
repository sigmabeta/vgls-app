# `:vgls:common:images:api`

> The configuration for the branded placeholder Sheet shown while a Page loads.

## Contents

- `LoadingIndicatorConfig`: the Song title, game name, composers, page number, loader size and optional
  max width/height used to render a loading Page.

It lives apart from the Coil fetchers in `:vgls:common:images:real` so shared UI and previews can build
a placeholder config without depending on an image loader.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** kotlinx-collections-immutable and SAGE's `:common:images` (`api`).
- **Tests:** none in this module.
