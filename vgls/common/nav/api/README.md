# `:vgls:common:nav:api`

> The app's route table, SAGE-backed route codec and deep-link parser.

## Contents

- `Destination`: every route descriptor (`home`, `browse`, `search`, `menu`, `parts`, `games`,
  `composers`, `songs`, `songs/viewer`, `songs/viewer/setlist`, `difficulties`, `tags`, `tags/value`,
  `favorites`, `setlists`, `setlists/pick`, `licenses`, `updates`, `offline`, `offline/updates`) with
  no-arg/one-id/two-arg route-string builders that encode their typed route through
  `VglsRouteCodec` (falling back to the typed route's text when it has no URL), templates and
  `isImplemented`.
- `VglsRoute` / `VglsRouteCodec`: the typed route wrapper (destination plus typed args) and its
  rules on SAGE's `:common:route-url` `RouteUrlCodec`. Rules are generated from
  `Destination.destName.split('/')` literals and `ArgType` (`NONE` none, `LONG` one
  `PositiveLongArg`, `TWO` `PositiveLongArg` plus `NonNegativeIntArg` for the viewer page and two
  `PositiveLongArg`s for the device-local Setlist reader, `STRING` no rule). The codec is strict:
  absolute URLs, queries, fragments, trailing slashes, empty segments and whitespace are rejected;
  ids are digits-only and re-render canonically (`games/007` -> `games/7`).
- `DeepLink`: parses `vgleadsheets://<route>` links into typed `VglsRoute`s through SAGE's
  `DeepLinkParser` and `DeepLinkPolicy` (`scheme = "vgleadsheets"`, no bare paths, strict syntax,
  `linkable` excludes `NONE` and `SETLIST_READER`). Ids are parsed and re-rendered canonically; the
  Setlist reader is not linkable.

Features navigate by emitting route strings rendered by the `Destination` builders;
`:vgls:common:nav:real` (`NavViewModel`) decodes them through `VglsRouteCodec`, the scaffold maps
the typed routes to screens, and the platform entry points hand deep links to `NavViewModel`.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and `jvmTest`.
- **Dependencies:** SAGE's `:common:nav` and `:common:route-url` (`api`); JUnit 4 in tests.
- **Tests:** `DeepLinkTest` pins linkability, typed parsing, case rules, id/page parsing, builder
  round trips and rejection cases; `DestinationTest` pins route builders and templates;
  `VglsRouteCodecTest` pins every destination's decode/encode/canonical form, builder round trips,
  undecodable text for routes with no URL, bounds and malformed route rejection.
