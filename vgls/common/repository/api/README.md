# `:vgls:common:repository:api`

> The Setlist repository contract: the named, saved running orders of Songs and the edits a screen can
> make to them, without exposing how or where they are stored.

## Contents

- `SetlistRepository`: reads every Setlist, one Setlist and its resolved entries as flows, and creates,
  edits and deletes them.

The interface returns model types (`Setlist`, `SetlistEntry`) and coroutine `Flow`s only. Song lookup,
the clock and catalog-change signals are implementation concerns of `:vgls:common:repository:real`.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android and JVM; **Source set:** `src/commonMain/kotlin`.
- **Namespace:** `com.vgleadsheets.repository.api`.
- **Dependencies:** `:vgls:common:model:api` for `Setlist`, `SetlistEntry` and `Song`; SAGE's
  `:common:coroutines` for `Flow`.
- **Tests:** none in this module; the storage behaviour is pinned by `:vgls:common:repository:real` and
  the apps' persistence and UI tests.
