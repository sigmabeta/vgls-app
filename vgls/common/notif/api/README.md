# `:vgls:common:notif:api`

> VGLS's notification categories, state hydration and the factory that creates SAGE's
> `NotifManager` for the app.

## Contents

- `VglsNotif` = SAGE's `Notif`; `VglsNotifState` = `NotifState`; `VglsNotifManager` = `NotifManager`.
- `NotifCategory`: the app's notification categories — `APP_UPDATE`, `VGLS_UPDATE`, `ERROR`, `OTHER`.
- `NOTIF_STORAGE_KEY = "NotifManager.NotifState"`: the storage key the state is persisted under.
- `createNotifManager(storage, scope, hatchet)`: wraps SAGE's `StorageNotifManager`, registering the
  app's categories and action deserializer so saved notifications survive restarts.

App graphs provide `NotifManager` with this factory; the Updates feature and `AppVersionManager`
add the update notifications it shows.

## Module facts

- **Plugins:** `sage.kmp` + Kotlin serialization; **Targets:** Android + JVM; **Source sets:**
  `commonMain` and `commonTest`.
- **Dependencies:** `:vgls:common:strings:api` and SAGE's appcomm, notif, logging and storage-common
  modules (`api`), plus kotlinx-serialization-json.
- **Tests:** `NotifManagerTest` (5 tests) pins one-time cleanup, startup load ordering, quick adds,
  add/remove and legacy JSON migration.
