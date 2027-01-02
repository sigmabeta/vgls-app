# `:apps:jvm`

> The desktop (JVM) application: Compose for Desktop entry point, JVM graphs, local SQLite store,
> window/lifecycle handling and packaging.

## Contents

- **Build and packaging**: applies `sage.jvm` (`androidApiCheck = false`), `metro`, Compose compiler and
  Compose Multiplatform and `sage.desktop.app`. The application main class is
  `com.vgleadsheets.jvm.MainKt`, packaged with jpackage for Deb, Rpm, Msi and Dmg under package name
  `vgleadsheets` or `vgleadsheets-nightly`, with icons, Windows upgrade UUID and bundle id
  `com.vgleadsheets`; the icons in `icons/` and `src/main/resources/icons/`, and the splash at
  `src/main/splash/splash.png`, are generated, so don't edit them by hand; `sage.desktop.app` fills
  the runtime with every module the building JDK can link,
  and `-Pvgls.jvm.jpackageJdk` can supply a JDK.
  Published packages come from Compose's shrunk release tasks (`packageReleaseDeb`, `packageReleaseRpm`,
  `packageReleaseMsi`, `packageReleaseDmg`); the plain local tasks (`createDistributable`, `packageDmg`, …) are
  unshrunk. See [SAGE's releasing doc](../../sage/docs/releasing.md#shrunk-desktop-packages).
  SAGE's desktop-app convention supplies build info under package `com.vgleadsheets.jvm`, with
  fallbacks (version name `desktop`, code 1, branch `desktop`) and `VGLS_BUILD_*` /
  `-Pvgls.build.*` overrides (the CI workflows set `VGLS_BUILD_BRANCH`), and passes
  `VGM_METADATA_URL` as a Java option.
- **Entry point**: `Main.kt` disables XRender (`sun.java2d.xrender=false`), builds `JvmVglsGraph`,
  starts `SetlistUpkeep` and calls `runDesktop`. `DesktopMain` initialises the Coil singleton image
  loader, opens the `Window` with persisted window state, the app title from
  `VglsStringId.APP_NAME` and the window icon, closes the splash, installs back handling
  (`BackKeyHandler` / `DesktopShellPlatformBack`),
  the root `ViewModelStoreOwner`, and provides `LocalMetroViewModelFactory`,
  `LocalSheetDecoderSource`, `LocalShellPlatformBack` and `ProvideVglsRenderers`. `NavViewModel`'s
  activity events map `Finish` to exit, `LaunchUrl` to the desktop browser and `Restart` to a no-op;
  the first CLI argument is opened as a launch link.
- **Telemetry and crash reporting**: `main` calls `startTelemetry()` as soon as the graph exists. `JvmTelemetryBindings`
  supplies the desktop's part; its files are in the app's data directory, which `-Dvgls.dataDir` overrides.
- **Platform services**: `JvmNetworkStatusProvider` extends SAGE's probing provider (initially
  online, polls TCP port 53 on public DNS servers every 10 seconds, checks sooner on focus, probes
  the API on initial check and logs transitions). `DataDirMigration` moves the old
  `~/.vgleadsheets` directory into SAGE's app data directory (`vgleadsheets` XDG / `VGLeadSheets`
  native) with locking, staging and a fallback. `JvmOfflineWorkScheduler` is a no-op,
  `DelayManagerImpl` is the list delay, and `LaunchLink` parses the CLI link.
- **Graph**: `JvmVglsGraph` composes `JvmPlatformModule`, `JvmAppModule`, `JvmApiModule`,
  `JvmDataModule`, `JvmDatabaseModule` (Room over bundled SQLite), `JvmImagesModule` and
  `JvmNetworkModule`; `JvmUserContentDatabase` provides the local user-content database. The graph
  includes every shared module, the repository/conversion/database/network/downloader/offline
  modules and every feature `real` module, so desktop runs the same feature ViewModels as Android.
- **Images**: uses Coil core with the Ktor 3
  fetcher.

The desktop app is run and tested directly on the JVM, which makes it the main place the shared
storage, retention and download logic is tested end to end.

## Module facts

- **Plugins:** `sage.jvm`, `metro`, Compose compiler, Compose Multiplatform, `sage.desktop.app`;
  **Target:** JVM only; **Source sets:** `src/main/java` and `src/test`.
- **Dependencies:** all shared, repository, database, network, downloader, offline, settings, UI,
  PDF, image, strings, navigation and feature modules; Ktor/OkHttp, Room + bundled SQLite,
  Compose Multiplatform desktop, Coil core/ktor3, SAGE desktop/appdirs/atomic-files helpers.
- **Tests** (JUnit 4 with test-support helpers in `src/test`): `JvmTelemetryLaunchTest` (the real graph's launch against a loopback collector), `JvmNetworkStatusProviderTest` (13),
  `DataDirMigrationTest` (7), `LaunchLinkTest` (3), `OpenSheetUpdateTest` (4),
  `SetlistCatalogRefreshTest` (1), `CatalogDatabaseMigrationTest` (1),
  `SheetRetentionPendingChangesTest` (4), `UserContentPersistenceTest` (19),
  `RealSheetDownloaderTest` (1), `UnrenderableSheetTest` (11),
  `PendingSheetChangeDataSourceTest` (1), `WindowIconResourceTest` (1), `SheetRetentionTest` (27) and
  `SheetRetentionConcurrencyTest` (11). Together they pin the desktop platform services, catalog and
  user-content persistence and migrations, and Sheet download/retention behaviour.
