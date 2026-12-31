plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.sage.compose.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.ui.viewer"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                implementation(projects.vgls.common.telemetry.api)
                api(libs.androidx.lifecycle.runtimeCompose)
                api(libs.sage.common.wakelocks)
                api(projects.vgls.common.nav.api)
                implementation(projects.vgls.common.pdf.api)
                implementation(projects.vgls.common.downloader.api)
                implementation(projects.vgls.common.ui.components.api)
                implementation(libs.sage.common.ui.composables)
                implementation(libs.sage.common.ui.listScreens)
                implementation(projects.vgls.common.viewmodel.base.real)
                implementation(projects.vgls.common.repository.api)
                implementation(projects.vgls.common.bitmaps.real)
                implementation(libs.sage.common.appcomm)
                implementation(projects.vgls.common.appcomm.api)
                implementation(libs.sage.common.ui.iconsReal)
                implementation(libs.sage.common.pdf)
                // The Sheet is shown in SAGE's page strip, the same on Android and desktop.
                implementation(libs.sage.common.ui.pageStrip)
                // Its Turn buttons, keys, error page, and when the app bars hide.
                implementation(libs.sage.common.ui.viewerControls)
                implementation(projects.vgls.common.ui.theme.api)
                implementation(libs.sage.common.logging)
                implementation(libs.kotlinx.collections.immutable)
                implementation(libs.metrox.viewmodel)
                implementation(libs.metrox.viewmodel.compose)
                implementation(projects.vgls.common.strings.api)
                implementation(projects.vgls.common.settings.display.real)
                implementation(libs.sage.common.di)
                implementation(projects.vgls.common.images.api)
                implementation(projects.vgls.common.timers.api)
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(projects.vgls.common.repository.real)
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(projects.vgls.common.testing)
                implementation(libs.sage.testing.testSupport)
                implementation(libs.sage.common.time)
                implementation(libs.sage.common.settings.general)
                implementation(libs.sage.common.debug)
                implementation(projects.vgls.common.database.api)
                implementation(projects.vgls.common.environment.api)
                implementation(projects.vgls.common.settings.part.real)
                // The Setlist strip's save-and-restore spec.
                implementation(libs.jetbrains.compose.ui.test)
            }
        }
    }
}
