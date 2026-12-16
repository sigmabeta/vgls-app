# `:vgls:common:nav:api`

> The app's route table and deep-link parser.

## Contents

- `Destination`: every route descriptor (`home`, `browse`, `search`, `menu`, `parts`, `games`,
  `composers`, `songs`, `songs/viewer`, `songs/viewer/setlist`, `difficulties`, `tags`, `tags/value`,
  `favorites`, `setlists`, `setlists/pick`, `licenses`, `updates`, `offline`, `offline/updates`) with
  no-arg/one-id/two-arg builders, templates and `isImplemented`.
- `DeepLink`: parses `vgleadsheets://<route>` links into canonical route strings. The scheme is
  case-insensitive and routes case-sensitive; query strings, fragments, empty segments, whitespace,
  malformed or overflowing ids are rejected; ids are re-rendered canonically. The Setlist reader is
  not linkable.

Features navigate by emitting route strings; `:vgls:common:scaffold:real` maps them to screens and
the platform entry points hand deep links to `NavViewModel`.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source sets:** `commonMain` and `jvmTest`.
- **Dependencies:** SAGE's `:common:nav` (`api`) for `RouteDescriptor`/`ArgType`; JUnit 4 in tests.
- **Tests:** `DeepLinkTest` pins linkability, round-tripping, case rules, id/page parsing and
  rejection cases; `DestinationTest` pins route builders and templates for every destination.
