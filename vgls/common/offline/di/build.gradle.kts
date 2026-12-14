plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.offline.di"
    }

    sourceSets {
        named("jvmSharedMain") {
            dependencies {
                api(projects.vgls.common.offline.real)
                implementation(projects.vgls.common.downloader.real)
                implementation(projects.vgls.common.repository.real)
                implementation(projects.vgls.common.network.api)
                implementation(libs.okio)
                implementation(libs.sage.common.connectivity)
                implementation(libs.sage.common.coroutines)
                implementation(libs.sage.common.logging)
                implementation(libs.sage.common.time)
                implementation(libs.sage.common.di)
                implementation(projects.vgls.common.timers.api)
            }
        }
    }
}
