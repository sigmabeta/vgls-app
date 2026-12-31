# `:vgls:common:ui:components:api`

> The app's shared Compose building blocks: renderers, section headers, Sheet page cards, the Sheet
> crossfade and preview/preview-renderer plumbing.

## Contents

- `vglsRenderers(showListItemDebugOverlay)` / `ProvideVglsRenderers`: the composition-local registry
  of app renderers (Section header, Sheet page, placeholder, PDF thumbnail) so shared SAGE screens
  and previews draw VGLS content. `showListItemDebugOverlay` passes SAGE's debug-row overlay through.
- `SectionHeader`, `SheetPageCard`, `SheetPageItem`, `SinglePageCard`: the list and page-card
  composables used by detail and list screens, with `Dimensions.marginSide = 16.dp`.
- `CrossfadeSheet`: crossfades placeholder → loaded page → error; pins that the page label is shown
  once so accessibility does not announce duplicates. It and `PdfThumbnail` lay the Page on the chosen
  paper as it loads, with SAGE's `PagePaperTransformation`.
- `PdfThumbnail`, `PlaceholderSheet`, `ReportFirstContent`: renderer integration and first-content
  reporting for lists.
- Preview support: `PreviewSheet`, `FakeBitmapDisplayer` and preview files, plus a Compose drawable
  blank staff.

## Why `SectionHeader` overrides SAGE's built-in renderer

SAGE's `SectionHeaderListModel` default renderer is
`sage/common/ui/composables/src/commonMain/kotlin/net/sigmabeta/sage/ui/composables/SectionHeader.kt`
(the `SectionHeaderListModel` branch in `ComposableMapping.kt`). VGLS registers its own
`com.vgleadsheets.composables.SectionHeader` for `SectionHeaderListModel` in `vglsRenderers`
(`contentFor`), so section headings keep the app's bordered title treatment (a 2 dp rounded border
around the heading, titleLarge typography at the app's line height) rather than SAGE's plain heading.
This is a deliberate product look that was kept when the app moved its list rows onto SAGE's shared
renderer suite (the bordered header was retained rather than replaced by the built-in renderer), and
the goldens pin it; `SectionHeader` remains the only app-local replacement of a built-in SAGE
renderer. If SAGE later supports a bordered header variant, the app should use it and delete this
override.

Every feature screen and the shell render through these components; `LocalSheetDecoderSource`
(`:vgls:common:pdf:api`) supplies decoding.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `sage.compose.uitest` + Compose Multiplatform,
  with Android resources enabled; **Targets:** Android + JVM; **Source sets:** `commonMain`,
  `androidMain` (previews) and `jvmTest` (mirrored to `androidDeviceTest`).
- **Dependencies:** SAGE's UI components/composables/page-paper/PDF/images-coil/perf modules, appcomm,
  bitmaps, images, pdf, theme, strings, trace and timers; Compose resources; preview tooling on
  Android.
- **Tests:** `CrossfadeSheetLabelTest` (3 tests) pins the label appears once across placeholder,
  error and rendered states; the spec also runs as an Android device test, and the screenshots in
  `:vgls:android:ui:previews:real` render these components in context.
