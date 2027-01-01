# `:vgls:common:strings:api`

> Every user-visible string's identifier, the Compose-resource loader behind SAGE's
> `StringProvider`, and the image-error message mapping.

## Contents

- `VglsStringId`: a `@Serializable` enum of the app's string ids (about 240), each named for its
  usage rather than its English text.
- `vglsStringIds`: the full list of ids the app loads — `VglsStringId.entries` plus SAGE's
  `SageComponentStringId.entries` and `SageSettingsStringId.entries` — shared by the loader, the
  preview string provider and its test.
- `loadVglsStrings()`: reads the module's single `strings.xml` Compose resources through SAGE's
  `loadStringTable` and maps every id in `vglsStringIds` (lowercased enum name) into a
  `StringProvider`.
- `Throwable.imageLoadErrorStringId()`: maps SAGE network/HTTP exceptions to the matching
  `ERROR_IMAGE_*` id for image failures.

The module owns the only `strings.xml`; every feature, screen and notification references ids from
here rather than literal text. Strings are translated per locale by the Compose resource pipeline.
The `@Preview` / Paparazzi string provider lives in `:vgls:android:ui:previews:real`, which is the
only consumer that may depend on SAGE's screenshot harness.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + Kotlin serialization + `sage.compose.resources`;
  **Targets:** Android + JVM; **Source sets:** `commonMain` (ids, loader,
  error mapping) and `jvmTest` (string-table coverage); **Resources:**
  `commonMain/composeResources/values/strings.xml`.
- **Dependencies:** SAGE's UI strings and connectivity modules (`api`), SAGE's string-resources
  module, JetBrains Compose resources, kotlinx-serialization-core.
- **Tests:** `VglsStringsTest` (`jvmTest`) asserts through SAGE's `assertStringTableCovers` that the
  loaded table has non-blank text for every id in `vglsStringIds`, and pins the recent-search
  remove label with its placeholder; strings are
  also rendered and asserted through the UI specs in `:vgls:common:uitest` and the screenshots in
  `:vgls:android:ui:previews:real`.
