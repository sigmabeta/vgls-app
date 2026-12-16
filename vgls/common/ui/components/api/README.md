# `:vgls:common:ui:components:api`

> The app's shared Compose building blocks: renderers, section headers, Sheet page cards, the Sheet
> crossfade and preview/preview-renderer plumbing.

## Contents

- `VglsRenderers` / `ProvideVglsRenderers`: the composition-local registry of app renderers (Sheet
  page, placeholder, PDF thumbnail) so shared SAGE screens and previews draw VGLS content.
- `SectionHeader`, `SheetPageCard`, `SheetPageItem`, `SinglePageCard`: the list and page-card
  composables used by detail and list screens, with `Dimensions.marginSide = 16.dp`.
- `CrossfadeSheet`: crossfades placeholder → loaded page → error; pins that the page label is shown
  once so accessibility does not announce duplicates.
- `PdfThumbnail`, `PlaceholderSheet`, `ReportFirstContent`: renderer integration and first-content
  reporting for lists.
- Preview support: `PreviewSheet`, `FakeBitmapDisplayer`, `PdfDisplayer` and preview files, plus a
  Compose drawable blank staff.

Every feature screen and the shell render through these components; `LocalSheetDecoderSource`
(`:vgls:common:pdf:api`) supplies decoding.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `sage.compose.uitest` + Compose Multiplatform,
  with Android resources enabled; **Targets:** Android + JVM; **Source sets:** `commonMain`,
  `androidMain` (previews) and `jvmTest` (mirrored to `androidDeviceTest`).
- **Dependencies:** SAGE's UI components/composables/PDF/images-coil/perf modules, appcomm, model,
  bitmaps, images, pdf, theme, strings, trace and timers; Compose resources; preview tooling on
  Android.
- **Tests:** `CrossfadeSheetLabelTest` (3 tests) pins the label appears once across placeholder,
  error and rendered states; the spec also runs as an Android device test, and the screenshots in
  `:vgls:android:ui:previews:real` render these components in context.
