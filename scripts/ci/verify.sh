#!/usr/bin/env bash
#
# verify.sh — run the same verification tasks CI runs, summarize pass/fail, and collate every
# task's artifacts (reports, Paparazzi diffs, the debug + release APKs) into one folder.
#
# Mirrors the verification jobs in .github/workflows/ci.yml. CI splits these across parallel jobs;
# locally they run sequentially and independently: a failing task does NOT stop the others, so one
# run gives you the full picture. Differences from CI, on purpose:
#   - The Gradle daemon is left on (faster local reruns; CI uses --no-daemon in throwaway containers).
#   - --max-workers is left at the machine default.
#   - The local-only rows CI does not run: the `download-page` config check, the `shell-test` script
#     test, and the scaled-timer UI specs (`ui-scaled`).
#   - Both `apk` (assembleDebug) and `apk-release` (assembleRelease) run. Release builds locally because
#     signing falls back to the committed dev keystore, so the release APK is dev-signed, not upload-signed.
#   - CI's android-lint job (`:apps:android:lintRelease`) isn't a separate task here, but `apk-release`
#     compiles the same release variant; run `./gradlew :apps:android:lintRelease` for the lint checks.
#   - The Google Play publish path is not mirrored here (needs the Play + upload-signing secrets); it's
#     a separate CI workflow (.github/workflows/release.yml), as are the desktop installers and the
#     GitHub Release (.github/workflows/build-dist.yml, called by release.yml and nightly.yml).
#     `shared-build` (:apps:jvm:createReleaseDistributable) compiles the desktop/JVM target and
#     assembles its shrunk jpackage app image — cheap insurance against android-only leaks in
#     commonMain, and against a broken nativeDistributions config or ProGuard shrink.
#
# The on-device `device-ui` and `device-startup` tasks (scripts/benchmark/device-{ui,startup}.sh) are NOT part
# of CI and are opt-in via --device-ui / --device-startup: each builds the minified benchmark APK, runs it on
# every attached phone and measures it once. They are
# independent: one failing does not discard the other's result. A script exits 3 for "skipped: no device",
# which is reported as SKIP and does not fail the run. Never use them where a farm run is in progress.
#
# Usage:
#   scripts/ci/verify.sh                       # run everything
#   scripts/ci/verify.sh host-test             # JVM unit tests only (every module's jvmTest/test; not Paparazzi)
#   scripts/ci/verify.sh detekt screenshot     # run only the named task(s)
#   scripts/ci/verify.sh --skip-apps           # everything except the heavy android builds (debug + release APK)
#   scripts/ci/verify.sh --rerun               # force every task to re-run (Gradle --rerun-tasks)
#   scripts/ci/verify.sh --device-ui           # also run the on-device Home scroll benchmark (opt-in, see below)
#   scripts/ci/verify.sh --device-startup      # also run the on-device cold and warm launch benchmark (opt-in)
#   scripts/ci/verify.sh --list                # list task names
#   VERIFY_OUT=/tmp/v scripts/ci/verify.sh     # override the output folder
#
set -uo pipefail

# The runner lives in the sage submodule. Without it (a clone made without --recurse-submodules)
# nothing below can run, so say what is wrong and how to fix it before sourcing.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
if [ ! -f "$ROOT/sage/scripts/verify-lib.sh" ]; then
  echo "error: the SAGE submodule is not initialised (sage/scripts/verify-lib.sh is missing)." >&2
  echo "       run: git submodule update --init --recursive" >&2
  exit 2
fi
# shellcheck source=/dev/null
. "$ROOT/sage/scripts/verify-lib.sh"

VERIFY_ROOT="$ROOT"
# Match CI's caching posture (build cache on; the configuration cache is on in gradle.properties); plain console
# for grep-able logs.
VERIFY_GRADLE_FLAGS=(--build-cache --console=plain)

# name | kind | command.  kind=gradle -> run "./gradlew <cmd> <flags>"; kind=shell -> run <cmd> as-is.
# Order = cheapest feedback first, then the heavy android builds. Mirrors the CI jobs.
VERIFY_TASKS=(
  "daemon-args|shell|sage/scripts/check-daemon-args.sh"
  "strings|shell|sage/scripts/check-user-facing-strings.sh --string-id-type VglsStringId"
  # The download page settings: SAGE's shared generator validates .sage/download-page.conf without
  # network, build or token.
  "download-page|shell|scripts/ci/gen-download-page.sh --check"
  # This runner's own script test: the task list, flags, skips and failures against stubs.
  "shell-test|shell|scripts/tests/verify-test.sh"
  "ktlint|gradle|ktlintCheck --continue"
  "detekt|gradle|detekt --continue"
  # Every sage.jvm module's main classes against the Android API at min SDK (SAGE's convention plugins).
  "android-api|gradle|androidApiCheck --continue"
  "screenshot|gradle|:vgls:android:ui:previews:real:verifyPaparazziDebug --continue"
  "host-test|gradle|hostTest --continue"
  # The UI specs again with the app's real-time UI timers scaled to 4% (the viewer's 1.5 s bars-hide
  # becomes 60 ms), so a timing race a slow CI runner would hit fails locally too.
  "ui-scaled|gradle|:vgls:common:uitest:jvmTest -Pvgls.uitest.timerScale=0.04"
  "shared-build|gradle|:apps:jvm:createReleaseDistributable"
  # The benchmark variant's own sources (Fixture bindings, restore receiver); the minified APK is not built.
  "benchmark-compile|gradle|:apps:android:compileBenchmarkKotlin"
  # The :benchmark test module (Scenarios and the device driver glue). Its ktlint and detekt run in the two
  # tasks above, like every module. The minified benchmark APK is not built here.
  "benchmark-module|gradle|:benchmark:compileBenchmarkKotlin"
  # Every sage.compose.uitest module's Android device-test classes (the specs mirrored onto the device).
  # Compile-only: no device or emulator needed.
  "device-test-compile|gradle|deviceTestCompile --continue"
  "apk|gradle|:apps:android:assembleDebug"
  "apk-release|gradle|:apps:android:assembleRelease"
)
# The heavy android builds, skippable with --skip-apps.
VERIFY_HEAVY="apk apk-release"
VERIFY_FLAGS=("--device-ui|device-ui" "--device-startup|device-startup")
# On-device, opt-in, one row per axis. The library adds the "device-<axis>" rows, marks them opt-in,
# copies build/perfbench-device/<axis>/current into the output folder and describes them in the
# summary. The library reports exit 3 from an opt-in task as SKIP, which is the "no device" flag.
verify_device_tasks ui startup

# Artifacts the generic sweeps (build/reports, JUnit XML) don't cover: only from tasks that ran.
verify_collect() {
  # Paparazzi failure / diff images live under build/paparazzi, not build/reports.
  if verify_ran screenshot; then verify_collect_tree build/paparazzi paparazzi; fi
  # A failed UI spec's screenshot and semantics dump. The scaled run keeps its own results, as the
  # generic JUnit XML sweep would mix them with the unscaled run's (the HTML report is under build/reports).
  if verify_ran host-test; then verify_collect_tree build/uitest-failures uitest-failures; fi
  if verify_ran ui-scaled; then
    verify_collect_tree build/uitest-failures-scaled uitest-failures-scaled
    verify_collect_tree build/test-results-scaled test-results-scaled
  fi
  # Debug APK.
  if verify_ran apk && [ -d apps/android/build/outputs/apk/debug ]; then
    mkdir -p "$VERIFY_OUT_DIR/apk"; cp -r apps/android/build/outputs/apk/debug/. "$VERIFY_OUT_DIR/apk/"
  fi
  # Release APK (dev-signed).
  if verify_ran apk-release && [ -d apps/android/build/outputs/apk/release ]; then
    mkdir -p "$VERIFY_OUT_DIR/apk-release"; cp -r apps/android/build/outputs/apk/release/. "$VERIFY_OUT_DIR/apk-release/"
  fi
}
verify_describe() {
  verify_desc paparazzi "screenshot diff/failure images (per module)"
  verify_desc uitest-failures "failed UI specs' screenshots and semantics dumps (per module)"
  verify_desc uitest-failures-scaled "the same, from the scaled-timer run (ui-scaled)"
  verify_desc test-results-scaled "JUnit XML from the scaled-timer run (ui-scaled)"
  verify_desc apk "debug APK (apps/android)"
  verify_desc apk-release "release APK (apps/android, dev-signed)"
}

verify_main "$@"
