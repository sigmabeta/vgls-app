plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.telemetry.di"
    }

    sourceSets {
        named("jvmSharedMain") {
            dependencies {
                api(projects.vgls.common.telemetry.real)
                // Crash files; the launch interface names their types.
                api(libs.sage.common.crash)
                implementation(libs.sage.common.di)
                implementation(libs.sage.common.appinfo)
                implementation(libs.sage.common.coroutines)
                implementation(libs.sage.common.logging)
                implementation(libs.sage.common.storage.common)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.sage.testing.testSupport)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
                implementation(libs.okio.fakefilesystem)
            }
        }
    }
}
