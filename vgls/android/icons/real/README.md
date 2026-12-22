# `:vgls:android:icons:real`

> The Android launcher and notification icon resources.

## Contents

- Adaptive launcher icons (`mipmap-anydpi-v26` and density mipmaps), vector drawables, notification
  icons and the icon background colour, all under namespace `com.vgleadsheets.icons`. The splash
  drawable takes its background from the theme's `md_theme_light_secondary` colour. There is no
  code; the module only ships Android resources.

`:apps:android` and `:vgls:android:activity:real` depend on it to resolve `R.drawable` launcher and
notification icons.

## Module facts

- **Plugin:** `sage.android`; **Target:** Android only; **Source set:** `src/main/res` (resources only).
- **Dependencies:** `implementation` on `:vgls:common:ui:theme:api` for the splash colour resource.
- **Tests:** none in this module.
