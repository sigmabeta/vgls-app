# `:features:parts:real`

> The Parts picker: chooses the musician's instrument and persists it.

## Contents

- `PartsListViewModel` (Metro-contributed), `State(selectedPart)` and
  `PartSelectorOption`: the enum maps each `Part` to its string id for the picker list.
- `Action.PartSelected(part)`: stores the choice through `SelectedPartManager` and navigates back. A changed part is recorded in Telemetry.

The top bar's part picker and the Browse settings open this screen; `:vgls:common:scaffold:real` maps
the `parts` route.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain` and `jvmTest`.
- **Dependencies:** `api` on analytics, model, nav, `:vgls:common:settings:part:real`, strings,
  viewmodel real, SAGE list and UI components; implementation on Metro ViewModel support and SAGE DI.
- **Tests:** `PartsListViewModelTest` (what counts as a change in Telemetry); selection is covered by the UI specs.
