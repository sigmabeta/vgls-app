# `:vgls:common:urlinfo:api`

> The value type describing the resolved environment URLs and selected part.

## Contents

- `UrlInfo(loaded, baseBaseUrl, apiBaseUrl, imageBaseUrl, pdfBaseUrl, partId)`: the resolved URLs
  once an environment and part are selected; `loaded` is false until both are known in real mode.
- `UrlInfo.requirePartId()`: returns `partId` or throws with a clear message when no part is selected.

`:vgls:common:urlinfo:real` produces it; the downloader, image fetchers and fake APIs consume it.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** none.
- **Tests:** none in this module.
