# `:vgls:common:appcomm:real`

> Serialises the app's notification actions into SAGE's generic action form and back.

## Contents

- `ActionDeserializer`: maps `SageAction` to `GenericAction` and recreates it later. It handles the
  actions that can be persisted in a notification (`VglsAction.RefreshDbClicked`,
  `DbSeeWhatsNewClicked`, `AppSeeWhatsNewClicked`, and `SageAction.InitWithId`). A missing action stays
  `null`; an unknown generic type recreates as `null` and is logged; serialising an unsupported action
  throws.

`AppVersionManager`, `RealUpdateManager`, `NotifModule` and both app graphs use this class so a stored
notification's action still works after the process restarts.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** `:vgls:common:appcomm:api` (`api`), SAGE's `:common:appcomm` and `:common:logging`
  (`api`), and SAGE's `:common:di` (`implementation`).
- **Tests:** none in this module; `UpdateManagerTest` in `:vgls:common:repository:real` and the UI
  specs exercise notification actions end to end.
