# `:vgls:common:ui:theme:api`

> The app theme: colour schemes, Sheet paper colours, typography and Android XML theme resources.

## Contents

- `AppTheme(darkTheme: Boolean?)`: the Compose theme, delegating to SAGE's `SageTheme` and following
  the system when `darkTheme` is null, with `VglsLight` and `VglsDark` schemes.
- `AppThemeMenu`: the fixed-scheme menu theme, delegating to SAGE's `SageThemeMenu` with `VglsMenu`.
- `LocalSheetColorMode` and `paperColor` / `contentColor` / `contentColorFilter`: map the light, dark
  and gentle Sheet colour modes onto page colour and ink colour, used by the Sheet renderer and PDF
  preview.
- `vglsTypography(brand: Boolean)`: the app's type scale built on SAGE's typography, using the
  MuseJazz brand face when requested.
- Android XML themes/colours in `androidMain` resources; `VglsAppTheme` remains for the preview
  manifests, while the running app takes SAGE's shared `Theme.Sage.Starting` launch theme.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` (Android resources enabled); **Targets:** Android +
  JVM; **Source sets:** `commonMain`, `androidMain` and `jvmTest`.
- **Dependencies:** `api` on `:vgls:common:model:api`; implementation on `:vgls:common:ui:fonts:real`,
  SAGE's theme wrapper and SAGE's typography; `androidMain` adds Material and preview tooling.
- **Tests:** `TypographyTest` pins every typography slot so an unintended scale change is caught.
