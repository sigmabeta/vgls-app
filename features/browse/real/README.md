# `:features:browse:real`

> The Browse screen: a link list to every way of exploring the catalog.

## Contents

- `BrowseViewModel` (Metro-contributed list ViewModel): combines the chosen part and the catalog's
  publish-date tag key into `State`, and opens the matching route when a link is clicked.
- `State(publishDateId: LCE<Long?>) : ListState`: title "Browse", and a list of
  `IconNameListModel` links — Sheets (Songs list), Favorites, Setlists, Offline, Games, Composers,
  Difficulty, Tags and, only when a publish-date tag value id is known, "By Publish Date".
- `Action.DestinationClicked(route: String)`: emits `NavigateTo` for the destination.

It is the compact-window entry point for tab destinations (the rail hides Favorites and Setlists) and
the catalogue browser for everything else; `:vgls:common:scaffold:real` maps its `browse` route to it.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `api` on analytics, SAGE list, viewmodel real, nav and repository; implementation
  on Metro ViewModel support, strings, SAGE UI components and DI.
- **Tests:** none in this module; the route list is rendered and clicked through in the UI specs in
  `:vgls:common:uitest`.
