plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.remaster.setlists"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                implementation(projects.vgls.common.telemetry.api)
                api(projects.vgls.common.analytics.api)
                api(libs.sage.common.list)
                api(projects.vgls.common.model.api)
                api(projects.vgls.common.nav.api)
                api(projects.vgls.common.offline.api)
                api(libs.sage.common.pdf)
                api(projects.vgls.common.repository.api)
                api(libs.sage.common.ui.components)
                api(libs.sage.common.ui.composables)
                api(projects.vgls.common.viewmodel.real)
                implementation(libs.metrox.viewmodel)
                implementation(projects.vgls.common.strings.api)
                implementation(libs.sage.common.di)
            }
        }
        named("commonTest") {
            dependencies {
                implementation(kotlin("test"))
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.sage.testing.testSupport)
                implementation(libs.sage.common.settings.general)
                implementation(libs.sage.common.debug)
                implementation(projects.vgls.common.analytics.fake)
            }
        }
    }
}
