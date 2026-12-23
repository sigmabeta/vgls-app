plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.sage.compose.kmp)
    alias(libs.plugins.sage.compose.uitest)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.search"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                implementation(projects.vgls.common.telemetry.api)
                api(libs.androidx.lifecycle.runtimeCompose)
                implementation(projects.vgls.common.strings.api)
                implementation(libs.sage.common.ui.composables)
                implementation(libs.sage.common.ui.searchScreen)
                implementation(projects.vgls.common.ui.list.api)
                implementation(projects.vgls.common.nav.api)
                implementation(projects.vgls.common.viewmodel.base.real)
                implementation(projects.vgls.common.repository.api)
                implementation(projects.vgls.common.pdf.real)
                implementation(projects.vgls.common.urlinfo.real)
                implementation(libs.sage.common.appcomm)
                implementation(libs.sage.common.search)
                implementation(libs.sage.common.ui.iconsApi)
                implementation(libs.metrox.viewmodel)
                implementation(libs.metrox.viewmodel.compose)
                implementation(libs.sage.common.di)
                implementation(projects.vgls.common.timers.api)
            }
        }
        named("androidMain") {
            dependencies {
                // Previews only.
                implementation(projects.vgls.common.ui.theme.api)
                implementation(libs.androidx.compose.ui.tooling.preview)
            }
        }
        named("jvmTest") {
            // JVM-only unit tests (SearchViewModelTest and its stubs), added to jvmTest only and not
            // mirrored onto the device by sage.compose.uitest.
            kotlin.srcDir("src/jvmTest/desktop")
            dependencies {
                implementation(projects.vgls.common.repository.real)
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.sage.testing.testSupport)
                implementation(libs.sage.common.settings.general)
                implementation(libs.sage.common.debug)
                implementation(projects.vgls.common.database.api)
                implementation(projects.vgls.common.model.api)
            }
        }
        // The plugin mirrors src/jvmTest/kotlin (SearchScreenTest) onto androidDeviceTest, which
        // declares the spec's shared test fakes again rather than inheriting jvmTest's dependencies.
        named("androidDeviceTest") {
            dependencies {
                implementation(libs.sage.testing.testSupport)
            }
        }
    }
}
