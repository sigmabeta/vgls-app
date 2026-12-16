# `:vgls:common:images:real`

> Coil keyers and Android fetchers/decoders for loading placeholders and non-PDF preview images.

## Contents

- `LoadingIndicatorKeyer` (`commonMain`): keys `LoadingIndicatorConfig` images by title, game and
  requested size so placeholders cache per Sheet.
- `LoadingIndicatorFetcher` (`androidMain`): generates the placeholder Sheet with
  `LoadingIndicatorGenerator` for Coil.
- `FakeOtherImageFetcher` / `FakeOtherImageDecoder` (`androidMain`): serve and decode local preview
  images through SAGE's `BitmapGenerator`.

The Android app registers these components in its Coil `ImageLoader`; desktop uses its own loader.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and
  `androidMain`.
- **Dependencies:** `commonMain` has Coil core/compose, kotlinx-collections-immutable,
  `:vgls:common:images:api` and SAGE's images; `androidMain` adds Coil OkHttp,
  `:vgls:common:bitmaps:real`, AndroidX core-ktx, SAGE's images-coil and DI modules.
- **Tests:** none in this module; placeholder and image behaviour is covered by UI specs and
  screenshots.
