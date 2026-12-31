# `:vgls:common:uitest`

> UI specs that drive the real VGLS shell over a Metro test graph, on the desktop JVM and on a device.

A test-only module: it has no main source. It hosts `RemasterAppUi`, the shell both apps show, through
SAGE's `:testing:uitest-harness` (`runSageUiTest`, `SageUiTest`). The specs live in `src/jvmTest/kotlin`,
and SAGE's `sage.compose.uitest` plugin mirrors them onto `androidDeviceTest`, so the same scripts run
in both places.

## Contents

- `VglsUiTest.kt`: `runVglsUiTest(launchLink = …) { … }` and the VGLS verbs (`clickWhenShown`,
  `clickBrowseLink`, `clickContentDescription`, `assertExistsWhenShown`, `awaitRoute`, `openLink`,
  `openSongDetail`, `openViewer`). Its `launchLink` hands a `vgleadsheets://…` link to the navigation
  ViewModel before the shell opens, as a cold start does; `fakeDigest()` and `fakeSongs()` read the
  fake API's seeded catalogue for a link that names an id. The catalogue arrives off the Compose
  clock, so the verbs that act on or assert loaded content wait for it first (10 s at most). When the
  test ends, the ViewModels are cleared and the graph's app scope is cancelled.
- `ViewerChromeVerbs.kt`: `runLaunchedViewerTest` for the viewer specs' shared launch link and wait,
  and the viewer's shared verbs for waiting on the app bars and recorded play (`awaitViewerPageShown`,
  `awaitChromeHidden`, `assertChromeShown`, `awaitSongPlayRecorded`).
- `TestWindow.kt`: the window the shell is hosted in, and `setWindowSize(width, height)`, which resizes
  it so a spec can turn the app between portrait and landscape. It fills the scene until a spec sets a
  size; `openViewer`/`awaitViewer` measure "fills the window" against it.
- `SetlistVerbs.kt`: selecting distinct Songs, building a Setlist straight through the repository,
  rewriting a Song's Page counts or alternate, and tapping an entry to open the reader. The viewer's
  verbs (Turns and other keys, swipes, zoom, where a Page is, the strip's accessibility actions) are
  in `VglsUiTest.kt`; a repeated Song's Pages share their descriptions, so they ask whether any Page
  so described is in view.
- `SetlistReaderVerbs.kt`: what the Setlist reader and strip specs share: three Songs with set Page
  counts, opening a Setlist, reading an entry in portrait or landscape (also the taller landscape by
  Page), and their window sizes and slow swipe duration.
- `harness/TestAppGraph.kt`: the Metro graph. It holds what the apps' graphs hold, with fakes where
  those would leave the test: `FakeVglsApi` over the seeded `FakeModelGenerator` (the apps' seed, so
  the catalogue has the names the specs use), an event bus that can hold off hiding the app bars
  while a spec reads them (`harness/ChromeHoldingEventDispatcher.kt`: the viewer hides them on a
  real-time timer, which a slow machine can outrun, and the harness switch that scales that timer and
  the app's other real-time UI timers), fake sheet downloads, SAGE's `FakeStorage`, a network
  that is online until a spec switches it off (`harness/ControllableNetworkStatusProvider.kt`), the
  apps' own offline wiring (`:vgls:common:offline:di`: the real Sheet store, the Offline downloader
  and the Setlist upkeep) over a PDF server a spec can hold, release and fail
  (`harness/ControllableSheetFetcher.kt`, bound by `harness/TestSheetFetcherBindings.kt` in place of
  the Sheet download API), and an image loader that draws a flat colour
  (`harness/FakeImageLoader.kt`). Home's sections are the apps' own plus one a spec can hold back
  (`harness/HeldHomeSection.kt`): it replaces `HomeModuleBindings` with the same sections and that one,
  which reports at once that it has nothing to show unless a spec holds it. Sheets open as flat-colour Pages with the catalogue's Page count
  (`harness/FlatColourSheetDecoderSource.kt`), unless a spec calls `readFromStore()` on it: then
  they open as the app opens them, from the store's readable copy (or a download, which fails
  offline), with the Pages of the file opened. It can fail the next opens, or the next opens of one
  Song's Sheet, and counts the Sheets open at once, so a spec can check that the Setlist reader keeps
  only a few open. Telemetry runs over an in-memory queue and sends nothing, unless a spec gives `createTestAppGraph` an endpoint
  and starts the reporter. One graph per test. `runVglsUiTest` starts the Setlist upkeep, as
  each app does once its UI is up, and the test app always counts as in the foreground so both the
  upkeep and background Sheet updates may download. Its `setUp`
  runs on the graph before the shell opens, for what must be in place first (holding Home's section).
- `HomeVerbs.kt`: waiting for Home's state to hold and be drawn (read from Home's ViewModel, which
  `VglsUiTest` records as it is created), and checking that a section header is on screen whole.
- `SetlistDownloadVerbs.kt`: the Download Setlist specs' verbs (seeding and editing Setlists, the
  network switch, catalog refreshes, holding and counting downloads, waiting for a Song's kept Sheets
  to be current, putting Sheets on the device without keeping a Setlist, removing one entry, opening
  a Setlist or the Setlists index by app link). A spec that checks nothing more downloads waits for
  the upkeep's next settled pass (`awaitUpkeepSettled`), never for a fixed time.
- `src/jvmTest/desktop` (desktop only, not mirrored): in-memory databases on the bundled SQLite driver,
  and Coil's desktop platform context.
- `src/androidDeviceTest` (device only): the instrumentation's target `Context`, in-memory
  databases in place of `AndroidDatabaseModule`'s on-disk ones, and the app's own screen-on lock
  (`harness/DeviceWakeLock.kt`) in place of the desktop's no-op. `ViewerWindowDeviceTest` checks what
  the viewer and the Setlist reader do to the window: the system bars hide and return, and the screen
  is kept on until they close.
- The specs: `HomeScreenTest` (a section that reports late still shows at Home's top) and
  `HomeOpeningTopTest` (Home's state, as its sections report, drawn by SAGE's list). Screen specs
  launch straight to the screen under test from a `vgleadsheets://…` link (`BrowseScreenTest`,
  `SearchScreenTest`, `MenuScreenTest`, the list and detail screens, Favorites, the offline
  screens, and `ViewerScreenTest`), waiting for the target's route first.
  `SetlistsScreenTest` keeps the Browse and rail click paths and opens the index by link for its
  creating cases. `SetlistEntriesScreenTest` and `SetlistEditScreenTest` open the Setlists index
  by link (or Song detail for creating one from the picker), then create or open their Setlist and
  tap into edit mode; edit mode has no link of its own. `ShellNavigationTest` keeps the click
  paths: tabs, Browse's links, the menu, list rows and the back stack. Specs that seed catalogue or
  Setlist data first open their target screen by link once the data exists: the Setlist download,
  readiness, retention and sheet update specs, and the Setlist reader and strip specs
  (`SetlistReaderTurningTest`, `SetlistReaderEntriesTest`, `SetlistReaderFailuresTest`,
  `SetlistStripTurningTest`, `SetlistStripLayoutTest`, `SetlistStripFailuresTest`), which then tap a
  Setlist entry to open the reader because the reader is not linkable. `TelemetryTest` covers what
  real use sends to a (mock) Telemetry collector and that none of the user's own text is in it;
  `ViewerAutoHideTest` covers the viewer's bars and recorded play through links, the viewer opened
  inside the running app, a Setlist entry, Back before the timer fires and leaving by tab.
  `ViewerPaperTest` checks that an open Sheet takes the paper chosen in the settings.
  `ViewerErrorTapTest` checks that a tap on a failed Sheet brings the app bars back, once.

## Running it

```sh
./gradlew :vgls:common:uitest:jvmTest                      # desktop; also part of hostTest
./gradlew :vgls:common:uitest:jvmTest -Pvgls.uitest.timerScale=0.04   # desktop with scaled timers
./gradlew :vgls:common:uitest:assembleAndroidDeviceTest    # builds the device test APK
./gradlew :vgls:common:uitest:connectedAndroidDeviceTest   # on a device (scaled timers by default)
./gradlew deviceTestCompile                                # compiles every module's device-test classes
```

To watch a device run with real timers, so the bars stay up long enough to see, pass
`-Pvgls.uitest.timerScale=1.0 -Psage.uitest.actionDelayMs=1500`.

`connectedAndroidDeviceTest` runs on every attached phone, so to split a quick device check over two
phones, name each phone with `ANDROID_SERIAL` and pass `--no-daemon`: a reused Gradle daemon can
keep an earlier `ANDROID_SERIAL`. Pass the Android runner's sharding arguments,
`-Pandroid.testInstrumentationRunnerArguments.numShards=2` with `.shardIndex=0` for one shard and
`.shardIndex=1` for the other:

```sh
ANDROID_SERIAL=<serial> ./gradlew --no-daemon :vgls:common:uitest:connectedAndroidDeviceTest \
  -Pandroid.testInstrumentationRunnerArguments.numShards=2 \
  -Pandroid.testInstrumentationRunnerArguments.shardIndex=0
ANDROID_SERIAL=<other-serial> ./gradlew --no-daemon :vgls:common:uitest:connectedAndroidDeviceTest \
  -Pandroid.testInstrumentationRunnerArguments.numShards=2 \
  -Pandroid.testInstrumentationRunnerArguments.shardIndex=1
```

Each spec then runs on only one phone, so full runs per phone are still needed before landing.

`deviceTestCompile` (part of `scripts/ci/verify.sh` and CI) compiles the `androidDeviceTest` tree of
every module applying `sage.compose.uitest`, without a device. Test dependencies of a mirrored spec
must be declared on `androidDeviceTest` as well as `jvmTest`; JVM-only unit tests and stubs belong in
`src/jvmTest/desktop`, which is added only to `jvmTest` and not mirrored. The same task is also
available per module as `<module>:compileAndroidDeviceTest` / `:assembleAndroidDeviceTest`.

### Timer scale

`-Pvgls.uitest.timerScale=<factor>` scales the app's real-time UI timers for the UI specs. On the
desktop JVM, unset means 1.0; on a device, unset means 0.04 through Gradle, because device runs
repeat the specs the desktop already runs with real timers. An explicit property wins in both
places, so `-Pvgls.uitest.timerScale=1.0` gives a phone real timers. The value reaches the desktop
JVM as the `vgls.uitest.timerScale` system property and a device run as the instrumentation argument
of the same name. `TestAppGraph` binds the scaled `:vgls:common:timers:api` `TimerScale` for the
ViewModels and provides it as `LocalTimerScale` for the composables, so the viewer's
bars-hide/buttons/history delays, Search's debounce/history/debug delays, the Sheet resize debounce
and the Setlist upkeep's retry delay all scale together. `scripts/ci/verify.sh` (`ui-scaled`) runs
the specs a second time with the factor at `0.04`; CI does not run the scaled pass. The viewer's
1.5 s bars-hide becomes 60 ms, so timing races surface locally as they do on a slow runner.
SAGE-owned timers (for example the search field's echo limit) are outside this seam.

The timer scale is an input of `jvmTest`, so a scaled run is never served the unscaled run's result.
A scaled run writes its JUnit XML to `build/test-results-scaled/jvmTest`, its report to
`build/reports/tests/jvmTestScaled` and its failures to `build/uitest-failures-scaled`, so it leaves
the unscaled run's in place; `scripts/ci/verify.sh` collects both.

On the desktop, a failed spec leaves a screenshot and a semantics dump in `build/uitest-failures`.
The desktop run is capped at 15 minutes, so a spec that never settles fails instead of hanging.
Each spec also has to finish within a minute of wall time (`runComposeUiTest`'s own limit), on CI's
slower runners too, so a long spec does only the gestures it needs.

The content loads off the Compose clock (database flows, navigation on the main dispatcher), so a
verb that asserts on it waits for it first: for the navigation to land, for a row to arrive, for an
order to hold. A spec on a slow machine sees the same states, later.
