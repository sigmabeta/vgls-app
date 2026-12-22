# Build from source

A modern, fully multiplatform Kotlin stack.

- **Kotlin Multiplatform**: shared code across Android and desktop (JVM)
- **Compose Multiplatform**: one UI for both targets
- **Metro**: compile-time dependency injection
- **Voyager**: navigation
- **Room**: the on-device catalog database
- **Kotlin Coroutines**: async work and sheet downloads

## Prerequisites

You need JDK 17 or newer and the Android SDK, with `sdk.dir` set in `local.properties`.

Clone with the `sage` submodule:

```sh
git clone --recurse-submodules https://github.com/sigmabeta/vgls-app.git
cd vgls-app
```

Already cloned without submodules? Initialize it first:

```sh
git submodule update --init --recursive
```

## Android

Assemble a debug APK:

```sh
./gradlew :apps:android:assembleDebug
```

Or install a debug build on a connected device:

```sh
./gradlew :apps:android:installDebug
```

Builds without a `google-services.json` leave out Firebase and work without one.

## Desktop

Run the desktop app (Compose Multiplatform, JVM):

```sh
./gradlew :apps:jvm:run
```

## Checks

`scripts/ci/verify.sh` mirrors CI's checks (ktlint, detekt, the Android API check, Paparazzi
screenshot tests, the JVM unit tests, the desktop build, the benchmark and Android device-test
compiles, and the debug and release APKs), plus local-only rows CI does not run (the download-page
and verify-runner script tests, and the UI specs a second time with the app's UI timers scaled to 4%,
`ui-scaled`, `-Pvgls.uitest.timerScale=0.04`), and prints a pass/fail summary. It does not run
Android lint; CI's `android-lint` job runs `:apps:android:lintRelease`.

```sh
scripts/ci/verify.sh
```
