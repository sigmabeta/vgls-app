# AGENTS.md — VGLeadSheets orientation

Orientation for coding agents. Keep this file lean; update it when a load-bearing
fact below stops being true.

**Before doing any work, pull the latest `sage`:** `git -C sage fetch origin main && git -C sage merge --ff-only origin/main`. If it
won't fast-forward (local sage changes or divergence), stop and ask rather than merging or resetting.

## What VGLeadSheets is

The mobile + desktop companion to www.vgleadsheets.com: browse and view sheet
music (PDF lead sheets) for video-game music, tailored for jam sessions. It fetches
the catalog from the live VGLS API, persists it to a Room database, and renders
sheet PDFs on device. Kotlin Multiplatform with Compose Multiplatform UI, targeting
Android (minSdk 26 / compileSdk 37.1) and desktop JVM (`:apps:jvm`).

## Architecture at a glance (verified 2026-07-03)

- **DI is Metro** (`dev.zacsweers.metro`), not Hilt (removed). App graphs are
  `@DependencyGraph(AppScope::class)`: `VglsAppGraph` in `apps/android`,
  `JvmVglsGraph` in `apps/jvm`. View-models are contributed with
  `@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())` + `@Inject`
  and resolved in Compose via `metroViewModel<VM>()`. `AppScope` lives in the `sage/`
  submodule (`net.sigmabeta.sage.di.AppScope`, referenced by FQCN). A module that
  owns a `@ContributesIntoMap` VM must be a **direct compile dep of the graph module**
  (Metro only aggregates from the compile classpath) — that's why each app depends on
  every feature module (via `:features:all:di` on Android).

- **Navigation is Voyager** (`cafe.adriel.voyager`), not AndroidX Navigation
  (removed). There is no `NavHost`/`NavBackStackEntry`/`SavedStateHandle`. Screens are
  Voyager `Screen`s; `NavViewModel` in `:vgls:common:nav:real` decodes route strings through
  SAGE's `:common:route-url` codec (`VglsRouteCodec`) as deep links also do, and
  `vgls/common/scaffold`'s `VglsScreens.kt` maps the typed route (`Destination`) to a `Screen`
  via `screenForRoute`. The shell is SAGE's `SageTabShell`
  (one Voyager stack per tab; tabs in `VglsTabs.kt`), and `NavViewModel` drives its
  `ShellNavigator` off the `SageEvent` bus. Screen args are passed to assisted VM
  factories as typed values.

- **KMP source sets**: pure Kotlin → `src/commonMain/kotlin/`. Code that needs `java.*`
  (or is otherwise JVM-bound) → `src/main/java/`, which SAGE's KMP plugin maps to the
  `jvmSharedMain` intermediate source set that both `androidMain` and `jvmMain` depend
  on. Platform-only code → `src/androidMain` / `src/jvmMain` via `expect`/`actual`.
  **Rule: if code CAN be in `commonMain`, it MUST** — verify with
  `compileCommonMainKotlinMetadata`. Converting a module to KMP needs no file moves;
  hoist to `commonMain` incrementally.

- **Module layout** — `<root>:<platform>:<domain>:<layer>`:
  - roots: `:apps:{android,jvm}` (the two entry points), `:vgls:common:*` (the shared KMP
    library modules), `:vgls:android:*` (Android-only libraries), `:features:*` (one per screen).
  - layers: `:api` (interfaces/models/route types, KMP), `:real` (production impl),
    `:fake` (test/alt doubles + desktop stubs), `:di` (Metro `@Provides` wiring —
    `sage.jvm`/`sage.android` + `sage.di`, or `sage.kmp` + `metro` when the wiring must
    aggregate into both graphs). Impls in `:real` are plain classes (no Metro plugin);
    the `:di` module `@Provides` them.
  - Paparazzi screenshot tests live in `:vgls:android:ui:previews:real`, not per
    feature.
  - UI specs (the real shell over a Metro test graph with a fake API) live in
    `:vgls:common:uitest`; they run on desktop (`jvmTest`, part of `hostTest`) and on a
    device from the same files. A module applying `sage.compose.uitest` mirrors
    `src/jvmTest/kotlin` onto `androidDeviceTest`, so test dependencies are declared in
    both and JVM-only unit tests/stubs go in `src/jvmTest/desktop` (added to `jvmTest`
    only). See its README.

- **List rows render through SAGE's `:common:ui:composables`**; VGLS's own rows/images are
  registered in `vglsRenderers(showListItemDebugOverlay)` (`vgls/common/ui/components/api`, installed with
  `ProvideVglsRenderers`). The one deliberate built-in override is the bordered `SectionHeader`
  (justified in that module's README).
- **ViewModel bases:** list screens extend `VglsListViewModel`, which uses SAGE `ListViewModel`'s
  default scheduler/derivation from injected `dispatchers`/`delayManager`; the Settings screen extends
  SAGE's `SageSettingsViewModel` directly (both share `VglsScreenEvents` for event forwarding, back
  handling and foreground chrome); non-list screens extend `VglsViewModel` because SAGE has no
  non-list base (justified in `vgls/common/viewmodel/base/real/README.md`).
- **Screenshots:** the single shared previews leaf (`:vgls:android:ui:previews:real`) uses SAGE's
  screenshot harness; why it stays one module is recorded in its README.
- **Telemetry** is `:vgls:common:telemetry:*` over SAGE's, and the only thing that reports. A ViewModel records on
  `Telemetry` or `CatalogTelemetry`; SAGE's `Analytics` is bound for SAGE's own code and sends nothing but errors. Only
  the shell records screens. Only `CatalogTelemetry` takes a name or an id, and only the public catalogue's: never pass a
  Setlist, search text or anything typed. Anything new that is sent goes in `PRIVACY.md` in the same change.
- **UI guidelines:** follow [`sage/docs/ui-guidelines.md`](sage/docs/ui-guidelines.md) for the
  shell, top bar, list rows, settings and shared components.

- **The `sage/` submodule** provides the base infrastructure every module builds on:
  `AppScope`/DI, coroutines (`SageDispatchers`), logging (`Hatchet`), base UI
  components/strings/icons, the analytics/connectivity/storage/perf/appinfo/time
  interfaces, and the convention Gradle plugins (`sage.kmp`/`sage.android`/`sage.jvm`/
  `sage.di`/`sage.compose.*`). It's referenced by FQCN under `net.sigmabeta.sage.*`.
  It's a git submodule with its own build and version catalog — treat changes to it as
  needing explicit sign-off, and re-run `compileCommonMainKotlinMetadata` after a bump.

## Build / verify (no device, no emulator boot)

```sh
./gradlew :apps:android:assembleDebug   # Android build
./gradlew :apps:jvm:run                 # desktop window (Compose Multiplatform)
./gradlew detekt                        # static analysis
./gradlew ktlintCheck                   # lint (ktlint via the Gradle plugin; reports per module)
./gradlew ktlintFormat                  # auto-fix ktlint findings
./gradlew :vgls:android:ui:previews:real:verifyPaparazziDebug   # screenshot tests
./gradlew deviceTestCompile             # every module's Android device-test classes (no device)
scripts/ci/verify.sh                    # the full CI-mirroring suite (see below)
```

- **`scripts/ci/verify.sh`** mirrors CI's Gradle tasks (ktlint, detekt, the Android API check,
  Paparazzi, the JVM unit tests, a JVM shared build, the benchmark and Android device-test compiles,
  and the debug and release APKs), plus local-only rows CI doesn't run: the download-page config
  check, the verify-runner script test, and the UI specs again with scaled timers (`ui-scaled`,
  `-Pvgls.uitest.timerScale=0.04`). Tasks run independently (one failure doesn't stop the rest), and
  logs/reports/APK are collated under `build/verification/` with a pass/fail summary. It does not
  run Android lint — CI's `android-lint` job runs `:apps:android:lintRelease`. Run it before any
  `git push`, and only push if it reports `OVERALL: PASS`. `scripts/ci/verify.sh --list` /
  `--skip-apps` / `--rerun` / `<task-name>…` scope it.
- **Releasing** follows SAGE's one process ([`sage/docs/releasing.md`](sage/docs/releasing.md)):
  `main` is the only development branch, and **Cut a release** (`.github/workflows/cut-release.yml`)
  makes the squash-only `release` commit and tags it `X.Y.Z`, which starts **Release**. Release
  builds the desktop installers (deb/rpm/msi/dmg) and the upload-signed universal APK
  (`.github/workflows/build-dist.yml`), publishes them as the GitHub release, uploads the bundle to
  the Play **beta** track and stops; **Promote to production** (`promote.yml`) moves that same
  bundle to production. **Nightly** (`nightly.yml`) builds `main` every night as the rolling
  `nightly` prerelease, with a `.nightly` application id, three split APKs (arm64-v8a, x86_64 and
  universal) and the `vgleadsheets-nightly` desktop package. The published desktop packages come
  from Compose's shrunk release tasks
  (`packageReleaseDeb`/`packageReleaseRpm`/`packageReleaseMsi`/`packageReleaseDmg`); the plain
  `createDistributable` / `packageDmg` are local and unshrunk. Local packaging with
  `-Pvgls.jvm.jpackageJdk=<JDK with jpackage>` if the Gradle JDK lacks it; a release or nightly
  build without `UPLOAD_KEY`/`UPLOAD_KEYPASS` fails its signing check.
- Both **detekt and ktlint** gate commit/push — run both (verify.sh does).
- Kotlin and Android lint warnings, and Gradle deprecations, fail the build
  (`warningsAsErrors` and `org.gradle.warning.mode=fail` in `gradle.properties`). Fix the cause;
  don't suppress it.
- When touching shared code, also compile the JVM target, not just Android:
  `assembleDebug` does **not** build the JVM/desktop target, so an android-only leak in
  `commonMain` slips through. Use `:apps:jvm:classes` (or the module's
  `compileKotlinJvm` / `compileCommonMainKotlinMetadata`).
- Paparazzi: `verifyPaparazziDebug` *checks* the goldens; `recordPaparazziDebug` overwrites
  them (git-LFS). **Presenting screenshots to the user for review:** run `scripts/dev/paparazzi-diff.sh` and
  follow "Presenting screenshots for review" in
  [`sage/CODING_STANDARDS.md`](sage/CODING_STANDARDS.md#presenting-screenshots-for-review). Only
  re-record when the change is intentional and reviewed.
- Device performance benchmarks (`scripts/benchmark/device-ui.sh`, `device-startup.sh`) and the
  offline benchmark build are described in [`docs/benchmark-app.md`](docs/benchmark-app.md).
- Don't boot an AVD to verify — stop after build + lint and hand device testing to the
  user.

## Landing work (hard gate)

Agents may push a branch, open a PR against `main`, and merge it, without asking each time.
`git push` is forbidden unless **both** of these hold — no exceptions, no "it's a tiny change":

1. **`scripts/ci/verify.sh` passes** (`OVERALL: PASS`) — the full CI-mirroring suite (ktlint, detekt,
   Paparazzi, JVM unit tests, the local-only script tests and scaled-timer UI specs, JVM shared
   build, the device-test compiles, debug APK). It does not run Android lint; run
   `./gradlew :apps:android:lintRelease` too before pushing.
2. **If any screenshot changed, `scripts/dev/paparazzi-diff.sh` has been run and its summary presented
   to the user for approval** — report the most-divergent snapshots (AE%) and whether each change is intended; **the human must
   approve the screenshot changes** (and, if goldens need updating, explicitly OK the re-record —
   never re-record goldens on your own).

Merge only when every CI check has passed on the PR's head commit
(`gh pr merge <n> --squash --match-head-commit <sha>`); never use `--admin` or `--auto`, and never
push to `main` directly.

Releases stay the human's call: don't push a version tag, touch the `release` branch or run
**Cut a release** or **Promote to production** without being asked. Never force-push.

**Push the `sage` submodule too.** The main repo pins `sage` by commit hash. If you push a
main-repo commit whose gitlink points at a `sage` commit that isn't on the `sage` remote, CI's
submodule-init step fails (`upload-pack: not our ref …`) and the whole pipeline goes red. So
whenever the main repo is pushed, ensure the pinned `sage` commit is already pushed to
`git@github.com:sigmabeta/sage.git` first. SAGE's `main` takes changes only by PR, so land the SAGE
change there, then verify with `git -C sage branch -r --contains <pinned-hash>`.

## Agent skills

### Issue tracker

Configured in the agent's machine-level instructions, not in this repo. `.scratch/` is read-only
legacy history; never write new tickets there.

### Triage labels

Five canonical roles, label strings equal to role names. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: root `GLOSSARY.md` + `docs/adr/`. See `docs/agents/domain.md`.
