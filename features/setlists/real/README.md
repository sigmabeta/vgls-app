# `:features:setlists:real`

> The Setlists index and the Setlist screen: a musician's named, saved running orders.

- **`SetlistsViewModel`** (`SetlistsState`, `SetlistsAction`): the index, reached from Browse and the
  wide navigation rail. It lists every Setlist, most recently updated first, under a **New Setlist**
  action. New Setlist saves an empty Setlist named "Setlist N" (the smallest number no Setlist's name
  already uses) and opens it.
- **`SetlistViewModel`** (`SetlistState`): one Setlist, by id. It shows the Setlist's name as the
  title and its running order, which is empty for now.

Both are Metro-contributed list ViewModels: the index through `@ContributesIntoMap`, the Setlist
screen through an assisted `Factory` keyed by the Setlist id. The shell maps the `setlists` and
`setlists/<id>` routes to them in `VglsScreens.kt`.

## Plugins and source sets

`sage.kmp` + `metro`; everything is in `commonMain`.

## Dependencies

- `:vgls:common:repository:real` for `SetlistRepository`, the user-content storage.
- `:vgls:common:nav:api` for the routes, `:vgls:common:strings:api` for the text,
  `:vgls:common:analytics:api` for the screen ids.
- SAGE's `:common:list` and `:common:ui:components` for the list state and rows.

## Tests

The screens are covered by the UI specs in `:vgls:common:uitest` (`SetlistsScreenTest`); storage is
covered by `UserContentPersistenceTest` in `:apps:jvm`.
