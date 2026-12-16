# `:vgls:common:downloader:api`

> The Sheet download, file-store and retention contracts the viewer, offline downloads and tests share.

## Contents

- `SheetDownloader` (a SAGE `PdfFileSource`) and `SheetFileResult`, `SheetSourceType`.
- `SheetFile`, `SheetVariant`, `Song.offlineVariants()` / `offlineSheetFiles()`: every part and
  alternate a Song needs offline, including the Vocal-to-C fallback for Songs without lyrics.
- `SheetFileStore` and `SheetFetcher`: where Sheets live, whether they are readable, ensuring and
  deleting them; `UnreadableSheetException`.
- `SheetRetention`, `SheetCopy`, `SongChange`, `ProtectedSongs`: keeping the last readable copy of a
  Sheet through catalog refreshes and downloads.
- `StorageDirectoryProvider`, `FileUtils.fileReference`/`altSuffix`, and
  `Song.sheetPartApiId(selectedPartApiId)`.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and `jvmTest`.
- **Dependencies:** `:vgls:common:model:api`, okio and SAGE's `:common:pdf` (`api`).
- **Tests:** `OfflineVariantsTest` pins the part/alternate set a Song needs offline; `SheetPartTest`
  pins that Vocal falls back to Part C only for Songs with no lyrics and other parts are unchanged.
