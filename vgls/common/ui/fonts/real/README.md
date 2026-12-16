# `:vgls:common:ui:fonts:real`

> The bundled MuseJazz font used for brand headings and Sheet text.

## Contents

- `museJazzFontFamily()`: the Compose `FontFamily` built from the module's `musejazz_text.otf`
  Compose resource.
- `museJazzTypeface(context)` (`androidMain`): a `Typeface` from the same bundled asset for Android
  views/canvas use, falling back gracefully if the asset is missing.

`MuseJazz` is declared in `:vgls:common:ui:theme:api`'s `vglsTypography`; the loading and fake Sheet
generators in `:vgls:common:bitmaps:real` also draw with it.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + `sage.compose.resources`; **Targets:** Android +
  JVM; **Source sets:** `commonMain` and `androidMain`; **Resources:**
  `commonMain/composeResources/font/musejazz_text.otf` and an Android asset copy.
- **Dependencies:** JetBrains Compose resources (`api`).
- **Tests:** none in this module.
