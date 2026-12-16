# `:vgls:common:pdf:real`

> PDF cache keys, trace hooks and the fake renderer/decoder used by previews and the desktop app.

## Contents

- `PartCacheKeyHook`: turns a PDF config, page size and selected part into a renderer cache key that
  includes the part and, for a kept copy, the verified-at stamp, so a replaced Sheet's cache is
  invalidated.
- `DeletingRenderFailureHandler`: deletes a Sheet file after rendering it fails, when appropriate.
- `PdfTrace`, `VglsPdfRenderTrace`, `VglsPdfRegionTrace`: the trace events emitted for rendering work.
- Fake infrastructure: `FakeBitmapRenderer` (draws placeholder pages), `FakePdfImageDecoder`,
  `FakePdfImageKeyer` and `PdfConfigById.fakeCacheKey`, used by desktop, previews and tests.

The platform PDF renderers come from SAGE's PDF module; this module supplies the app-specific hooks
and the fake path.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain`, `androidMain`
  and `jvmTest`.
- **Dependencies:** SAGE PDF (`api`); coil core, okio, downloader, URL-info, trace and logging;
  `androidMain` adds bitmaps, AndroidX core-ktx, SAGE debug and logging. Tests use okio's fake
  filesystem.
- **Tests:** `PartCacheKeyHookTest` (5 tests) pins cache-key stability and invalidation for the
  selected part and kept copies.
