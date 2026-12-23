import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// Lists all plugins used throughout the project without applying them.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
    alias(libs.plugins.firebase.perf) apply false
    alias(libs.plugins.gradle.publisher) apply false
    alias(libs.plugins.gms) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.paparazzi) apply false
}

// Host (JVM) tests for every module, picked up automatically: KMP `jvmTest` and plain JVM `test`, and the Android app's
// `testDebugUnitTest` (its `test` would build every variant). The Paparazzi previews module is excluded: its snapshot tests have their own job and need the LFS goldens.
val hostTestTaskNames = setOf("jvmTest", "test")
val androidAppPath = ":apps:android"
val hostTestExcludedPaths = setOf(":vgls:android:ui:previews:real")
tasks.register("hostTest") {
    group = "verification"
    description = "Runs every module's JVM unit tests (not Paparazzi screenshot tests)."
    subprojects
        .filter { it.path !in hostTestExcludedPaths }
        .forEach { sub ->
            // Name-based lookup via withType keeps this lazy: a broad `tasks.matching` would realize
            // every registered task, including android ones that fail to create outside a real build.
            val names = if (sub.path == androidAppPath) setOf("testDebugUnitTest") else hostTestTaskNames
            dependsOn(sub.tasks.withType<Test>().matching { it.name in names })
        }
}

// Android device-test classes for every module that compiles them (`sage.compose.uitest` mirrors its
// specs onto `androidDeviceTest`). Compile-only: no device or emulator is needed.
val deviceTestCompileTaskNames = setOf("compileAndroidDeviceTest")
tasks.register("deviceTestCompile") {
    group = "verification"
    description = "Compiles every module's Android device tests (no device needed)."
    subprojects.forEach { sub ->
        // Name-based lookup via withType keeps this lazy, as for hostTest above.
        dependsOn(sub.tasks.withType<KotlinCompile>().matching { it.name in deviceTestCompileTaskNames })
    }
}
