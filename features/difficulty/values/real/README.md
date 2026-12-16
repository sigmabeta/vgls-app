# `:features:difficulty:values:real`

> The Difficulty values screen: songs grouped by difficulty value, displayed as labelled stars.

## Contents

- `DifficultyValuesViewModel(tagKeyId: String)` (assisted, Metro-contributed): loads the Tag key and
  its values, labels values 1–4 with `VglsStringId.DIFFICULTY_ONE`…`DIFFICULTY_FOUR`, builds the star
  list and navigates to the songs for a selected value.
- `State` and `Action` on the shared list-screen base.

Reached from the Difficulty list; `:vgls:common:scaffold:real` maps its route with the tag key id.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `api` on analytics, images, list, model, nav, repository, URL-info, viewmodel
  real and SAGE UI components; implementation on Metro ViewModel support, strings and SAGE DI.
- **Tests:** none in this module; the labels and navigation are covered by the UI specs.
