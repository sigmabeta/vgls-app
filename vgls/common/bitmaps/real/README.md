# `:vgls:common:bitmaps:real`

> Sheet geometry constants and colour helpers shared across platforms, plus Android bitmap generators
> for placeholder and fake Sheets.

## Contents

- `commonMain`: `SheetConstants` (sheet aspect ratio and minimum thumbnail dimensions), `ScalingType`,
  `BitmapSizeInfo`, and `Random.nextColor()`.
- `androidMain`: `BitmapUtils` (sizing/scaling calculations, blank and debug bitmaps),
  `LoadingIndicatorGenerator` (draws the branded loading placeholder Sheet) and
  `FakePdfImageGenerator` (draws a stand-in Sheet for fake/preview rendering), using the bundled
  `img_leadsheet_single_system_blank` drawable and the MuseJazz face.

Consumers: `:vgls:common:images:real` fetches loading placeholders with `LoadingIndicatorGenerator`;
`:vgls:common:pdf:real`'s fake decoder uses `FakePdfImageGenerator`; shared UI uses `SheetConstants`
and `BitmapSizeInfo`.

## Module facts

- **Plugins:** `sage.kmp` + `metro` (applied directly for the Android `@Inject` generators);
  **Targets:** Android + JVM; **Source sets:** `commonMain` and `androidMain` (with a drawable
  resource).
- **Dependencies:** `androidMain` uses AndroidX core-ktx, `:vgls:common:ui:theme:api`,
  `:vgls:common:ui:fonts:real`, SAGE's logging and DI modules.
- **Tests:** none in this module; the generated placeholders and Sheets appear in previews and UI
  specs.
