# `:vgls:android:icons:real`

> The Android launcher and notification icon resources.

## Contents

- Adaptive launcher icons (`mipmap-anydpi` and density mipmaps), the launcher foreground vector and
  the icon background colour, all under namespace `com.vgleadsheets.icons`. There is no code; the
  module only ships Android resources. These files are generated; don't edit them by hand.

`:apps:android` and `:vgls:android:activity:real` depend on it to resolve `R.mipmap` launcher icons.

## Module facts

- **Plugin:** `sage.android`; **Target:** Android only; **Source set:** `src/main/res` (resources only).
- **Dependencies:** none.
- **Tests:** none in this module.
