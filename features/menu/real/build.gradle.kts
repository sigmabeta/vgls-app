plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.remaster.menu"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                implementation(projects.vgls.common.telemetry.api)
                implementation(projects.vgls.common.appcomm.api)
                api(libs.sage.common.appinfo)
                api(libs.sage.common.list)
                api(projects.vgls.common.model.api)
                api(projects.vgls.common.nav.api)
                api(projects.vgls.common.repository.api)
                api(projects.vgls.common.offline.real)
                api(projects.vgls.common.settings.display.real)
                api(libs.sage.common.settings.general)
                api(libs.sage.common.time)
                api(libs.sage.common.ui.components)
                api(libs.sage.common.ui.settingsScreen)
                api(projects.vgls.common.strings.api)
                api(projects.vgls.common.viewmodel.real)
                implementation(libs.metrox.viewmodel)
                implementation(libs.sage.common.di)
            }
        }

        named("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.sage.testing.testSupport)
                implementation(projects.vgls.common.testing)
            }
        }
    }
}
