# `:vgls:common:downloader:real`

> The production Sheet store, network fetcher and viewer downloader.

## Contents

- `VerifiedSheetFileStore`: a concurrent `SheetFileStore` over the app's storage directory. Downloads
  stream into a per-call temp file, are checked for a whole PDF (`%PDF-` and an `%%EOF` tail), and
  are atomically moved into place. On Windows, replacing a file another process holds lands the new
  copy beside it as a versioned file and keeps the newest; deletes stop at an open copy. Whose targets
  are in flight is confined to one coroutine at a time, so a Sheet is never downloaded twice at once.
- `NetworkSheetFetcher`: fetches a Sheet's bytes through `SheetDownloadApi`, throwing SAGE's
  `HttpException` on a non-success response.
- `RealSheetDownloader`: resolves the Song, part and alternate, and opens the Sheet through
  `SheetRetention.open`, refusing network downloads when the network status disallows API requests.

`:vgls:common:offline:di` wires the store and fetcher; the app graphs bind `RealSheetDownloader` and
translate the result into SAGE's PDF file source.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `jvmSharedMain`
  (`src/main/java`) and `jvmTest`.
- **Dependencies:** `:vgls:common:downloader:api` (`api`); okio, coroutines, Ktor client core,
  connectivity, logging, SAGE PDF, `:vgls:common:repository:real`, `:vgls:common:urlinfo:real`,
  `:vgls:common:network:api` and SAGE's DI module.
- **Tests:** `VerifiedSheetFileStoreTest` pins fetch/readability/replacement/cleanup behaviour;
  `SheetStoreRobustnessTest` pins deletion races, truncated/non-PDF rejection, concurrent ensures and
  sweep safety; `OpenSheetReplacementTest` pins the versioned-copy rules for updates of an open Sheet.
