# `:vgls:common:versions:real`

> Reports the installed app version and posts the never-launched, remaster and returning-musician
> notifications.

## Contents

- `AppVersionManager.reportAppVersion(versionCode)`: compares the passed version code with the value
  stored under `AppVersionManager.CurrentVersion` (0 means a first launch; 10000 marks the
  pre-remaster line) and posts one-time `VglsStringId` notifications for a first launch, a
  remaster migration or a returning user. Notifications use stored actions (via `ActionDeserializer`)
  and are marked one-time. A saved version higher than the installed one posts an error
  notification instead of writing a regression.

Both app entry points call it during startup; the notifications show in the Updates screen.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `jvmSharedMain`
  (`src/main/java`).
- **Dependencies:** `api` on SAGE appcomm/coroutines/logging/storage-common, `:vgls:common:notif:api`,
  `:vgls:common:repository:api` and `:vgls:common:strings:api`; implementation on
  `:vgls:common:appcomm:real`.
- **Tests:** none dedicated; startup reporting is exercised by the app launch and UI specs in
  `:vgls:common:uitest`.
