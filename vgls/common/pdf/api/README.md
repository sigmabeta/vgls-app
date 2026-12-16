# `:vgls:common:pdf:api`

> The Compose composition local that supplies SAGE's PDF decoder to shared UI.

## Contents

- `LocalSheetDecoderSource`: a `staticCompositionLocalOf<DocumentRegionDecoderSource>` with a
  default placeholder source. The shell provides the platform decoder source (Android PdfRenderer or
  the desktop fake) around the app UI.

Keeping the composition local here instead of with the renderer lets `:vgls:common:ui:components:api`
and previews read it without depending on `:vgls:common:pdf:real`.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp`; **Targets:** Android + JVM; **Source set:**
  `commonMain`.
- **Dependencies:** SAGE's `:common:pdf` (`api`).
- **Tests:** none in this module; renderer/preview behaviour is covered by the UI specs and
  screenshots.
