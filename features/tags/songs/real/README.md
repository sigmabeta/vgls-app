# `:features:tags:songs:real`

> The Tag value songs screen: the songs carrying one tag value.

## Contents

- `TagValueSongsViewModel(tagValueId: String)` (assisted, Metro-contributed): loads the tag value and
  its songs into the shared list state and navigates to a song's detail route on selection.
- `State` and `Action` on the shared list-screen base with Sheet previews.

Reached from the Tag values screen; `:vgls:common:scaffold:real` maps its route with the value id.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `api` on analytics, images, list, model, nav, repository, SAGE PDF/UI components,
  URL-info and viewmodel real; implementation on Metro ViewModel support, strings and SAGE DI.
- **Tests:** none in this module; the list is covered by the UI specs.
