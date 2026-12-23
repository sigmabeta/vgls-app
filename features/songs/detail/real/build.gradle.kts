plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.remaster.songs.detail"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                implementation(projects.vgls.common.telemetry.api)
                api(projects.vgls.common.analytics.api)
                implementation(projects.vgls.common.appcomm.api)
                api(libs.sage.common.images)
                api(libs.sage.common.list)
                api(projects.vgls.common.model.api)
                api(projects.vgls.common.nav.api)
                api(libs.sage.common.pdf)
                api(projects.vgls.common.repository.api)
                api(libs.sage.common.ui.components)
                api(projects.vgls.common.urlinfo.real)
                api(projects.vgls.common.viewmodel.real)
                implementation(libs.metrox.viewmodel)
                implementation(projects.vgls.common.strings.api)
                implementation(libs.sage.common.di)
            }
        }

        named("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.sage.testing.testSupport)
            }
        }
    }
}
