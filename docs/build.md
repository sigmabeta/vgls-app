# Build from source

A modern, fully multiplatform Kotlin stack.

- **Kotlin Multiplatform**: shared code across Android and desktop (JVM)
- **Compose Multiplatform**: one UI for both targets
- **Metro**: compile-time dependency injection
- **Voyager**: navigation
- **Room**: the on-device catalog database
- **Kotlin Coroutines**: async work and sheet downloads

## Prerequisites

You need JDK 25 or newer and the Android SDK, with `sdk.dir` set in `local.properties`.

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

## Telemetry

What the app sends is in the [privacy policy](privacy.md). A build sends nothing unless it was given both of
these in its environment:

```sh
SAGE_TELEMETRY_BUILD_URL=http://127.0.0.1:4318/v1/logs SAGE_TELEMETRY_BUILD_TOKEN=local ./gradlew :apps:jvm:run
```

Only `release.yml` and `nightly.yml` set them, from the `TELEMETRY_URL` Actions variable (the collector's address with
its whole path, such as `https://collector.example.com/v1/logs`) and the `TELEMETRY_TOKEN` secret, and only on
the Gradle steps that build what people install. With neither, the published apps send nothing; with only one,
the build fails and names the missing one. Don't set them anywhere else: a desktop build made with them reports,
whatever it was for. On Android only the `release` type takes them, and it refuses plain `http`.

A desktop build keeps its settings and files where the installed app does. Run it with the system property
`vgls.dataDir=<directory>` to keep them somewhere else.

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
