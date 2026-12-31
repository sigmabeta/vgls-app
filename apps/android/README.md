# `:apps:android`

> The Android application: manifests, build variants, application graph and the lifecycle glue that
> turns the shared modules into the installed app.

## Contents

- **Build and variants** (`build.gradle.kts`): applies `sage.android.app`, `sage.compose.android.app`,
  `sage.di`, `sage.app.versioning` and Gradle Play Publisher. Application id `com.vgleadsheets` with
  `.debug` / `.benchmark` suffixes; SAGE's `sage.android.app` minifies and resource-shrinks release builds by
  default (the benchmark variant inherits both). Release builds are signed with the upload key or development
  keystore, and checked for signing. The benchmark variant builds from
  release with debug signing and a `profileable` manifest. `buildConfig` is off; a custom
  `GenerateBuildConfig` task emits `DEBUG`, `BENCHMARK` and `VGM_METADATA_URL` into a generated class,
  and SAGE's `sageAndroidApp { buildInfoAsset = true }` packages the git branch and commit time as a
  `build-info.properties` asset in every variant, debug included. `VGLS_BUILD_BRANCH` and
  `VGLS_BUILD_TIME_MS` (or `-Pvgls.build.branch` and `-Pvgls.build.timeMs`) override them; the CI
  workflows set the branch, because a detached HEAD would give the short commit. Fixture assets are
  staged for the benchmark variant, and a nightly variant uses a separate application label. Compose
  stability config, compiler reports and test forks are configured here too.
- **Application and graph**: `VglsApplication` owns `VglsAppGraph` (Metro), implements
  `ActivityGraph`, the WorkManager `WorkerFactory`, reports startup app version, starts
  `SetlistUpkeep` on the first foregrounded Activity, schedules periodic offline downloads and
  enables perf output only in debug.
- **Telemetry and crash reporting**: `VglsApplication.onCreate` makes the graph and calls `startTelemetry()` before
  anything else. `AndroidTelemetryBindings` supplies Android's part: the endpoint, OkHttp, and the queue and crash files
  in `noBackupFilesDir`. See `:vgls:common:telemetry:di`.
- **Wiring**: `AppModule` provides `AppInfo` (from SAGE's `readAppInfo`), the notification manager, action
  deserializer and app-scoped helpers, and `PerfBackendModule` SAGE's no-op `PerfBackend`. Deep links, splash,
  edge-to-edge, system bars and version reporting are delegated to `:vgls:android:activity:real`.
  `VGM_METADATA_URL` comes from `local.properties`'s `vgm.metadata.url`, a `-P` property or the
  environment.
- **Launch theme**: the manifest names SAGE's `Theme.Sage.Starting`; `res/values{,-night}/colors.xml`
  declare `sage_launch_background` with `VglsLight.background` / `VglsDark.background`, and
  `res/values/drawables.xml` aliases `sage_launch_icon` to `@mipmap/ic_launcher`. The app owns no
  launch or window theme.
- **Dependencies**: every feature's `real` module via `features:all:di`, plus direct dependencies on
  nav, scaffold, licenses, viewmodel base and topbar so Metro sees their ViewModel contributions;
  WorkManager and WindowManager, Ktor/OkHttp for network, desugaring, and Compose.

The benchmark variant exists for Macrobenchmark baseline profiles; the main variant is what ships.

## Module facts

- **Plugins:** `sage.android.app`, `sage.compose.android.app`, `sage.di`, `sage.app.versioning`,
  Gradle Play Publisher; **Target:** Android only; **Source sets:** `main`, `benchmark`,
  `nonBenchmark`, `test` and resources.
- **Dependencies:** all shared, repository, database, network, downloader, offline, settings, UI,
  PDF, image, strings, navigation and feature modules; SAGE's Android resources/strings/logging/
  connectivity/coroutines/perf and UI modules; AndroidX Compose/WorkManager/WindowManager/activity;
  Ktor + OkHttp + kotlinx-serialization; desugaring library.
- **Tests:** `AndroidTelemetryLaunchTest` runs the real graph's launch against a loopback collector;
  `LaunchBackgroundTest` pins the launch window's light and dark backgrounds to `:vgls:common:ui:theme:api`'s
  schemes through SAGE's `assertLaunchBackgroundMatches`; `RemasteredActivityManifestTest` pins the
  Activity's known configuration changes, its lack of an own theme and the app's shared launch theme; the UI
  and flow behaviour is covered by the specs in `:vgls:common:uitest` and the screenshots in
  `:vgls:android:ui:previews:real`.
