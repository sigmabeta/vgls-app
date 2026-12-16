# `:features:tags:values:real`

> The Tag values screen: the values of one detail tag key.

## Contents

- `TagValuesViewModel(tagKeyId: String)` (assisted, Metro-contributed): loads the tag key and its
  values into the shared list state and navigates to the songs for a selected value.
- `State` and `Action` on the shared list-screen base.

Reached from the Tags list; `:vgls:common:scaffold:real` maps its route with the key id.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `api` on analytics, images, list, model, nav, repository, URL-info, viewmodel
  real and SAGE UI components; implementation on Metro ViewModel support, strings and SAGE DI.
- **Tests:** none in this module; the list is covered by the UI specs.
