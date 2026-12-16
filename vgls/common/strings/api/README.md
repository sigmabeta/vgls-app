# `:vgls:common:strings:api`

> Every user-visible string's identifier, the Compose-resource loader behind SAGE's
> `StringProvider`, and the image-error message mapping.

## Contents

- `VglsStringId`: a `@Serializable` enum of the app's string ids (about 240), each named for its
  usage rather than its English text.
- `loadVglsStrings()`: reads the module's single `strings.xml` Compose resources and maps each id
  (lowercased enum name) and SAGE's `SageComponentStringId` into a `StringProvider`.
- `rememberVglsStringProvider()` (`androidMain`): a preview string provider that probes the Compose
  resource reader and falls back to the written-out strings so `@Preview`s render without resources.
- `Throwable.imageLoadErrorStringId()`: maps SAGE network/HTTP exceptions to the matching
  `ERROR_IMAGE_*` id for image failures.

The module owns the only `strings.xml`; every feature, screen and notification references ids from
here rather than literal text. Strings are translated per locale by the Compose resource pipeline.

## Module facts

- **Plugins:** `sage.kmp` + `sage.compose.kmp` + Kotlin serialization + `sage.compose.resources`;
  **Targets:** Android + JVM; **Source sets:** `commonMain` (ids, loader, error mapping) and
  `androidMain` (preview provider); **Resources:** `commonMain/composeResources/values/strings.xml`.
- **Dependencies:** SAGE's UI strings and connectivity modules (`api`), JetBrains Compose resources,
  kotlinx-serialization-core.
- **Tests:** none dedicated; strings are rendered and asserted through the UI specs in
  `:vgls:common:uitest` and the screenshots in `:vgls:android:ui:previews:real`.
