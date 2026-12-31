plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.sage.compose.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.scaffold"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                // The apps hand the shell a `ScreenViewRecorder`.
                api(projects.vgls.common.telemetry.api)
                implementation(projects.vgls.common.nav.api)
                implementation(libs.metrox.viewmodel)
                implementation(libs.metrox.viewmodel.compose)
                implementation(libs.sage.common.di)
                implementation(libs.sage.common.settings.general)
                implementation(libs.sage.common.ui.listScreens)
                implementation(libs.sage.common.ui.settingsScreen)
                implementation(libs.sage.common.ui.voyager)
                implementation(libs.sage.common.ui.navScaffold)
                implementation(libs.sage.common.ui.tabShell)
                // Hides the shell's bars, and Android's system bars, for the viewer.
                implementation(libs.sage.common.ui.viewerControls)
                implementation(libs.sage.common.ui.pagePaper)
                implementation(libs.sage.common.ui.components)
                implementation(libs.voyager.navigator)

                implementation(projects.vgls.common.images.real)
                implementation(projects.vgls.common.licenses.real)
                implementation(projects.vgls.common.nav.real)
                implementation(libs.sage.common.ui.perfCompose)
                implementation(projects.vgls.common.ui.components.api)
                implementation(libs.sage.common.ui.composables)
                implementation(libs.sage.common.ui.iconsReal)
                implementation(projects.vgls.common.ui.list.api)
                implementation(projects.vgls.common.ui.theme.api)
                implementation(projects.vgls.common.viewmodel.base.real)
                implementation(projects.vgls.common.settings.display.real)
                implementation(projects.vgls.common.strings.api)
                implementation(libs.androidx.lifecycle.viewmodel)

                implementation(libs.sage.common.pdf)

                implementation(projects.features.topbar.real)

                implementation(projects.vgls.common.viewmodel.real)
                implementation(projects.features.home.real)
                implementation(projects.features.browse.real)
                implementation(projects.features.games.list.real)
                implementation(projects.features.games.detail.real)
                implementation(projects.features.composers.list.real)
                implementation(projects.features.composers.detail.real)
                implementation(projects.features.songs.list.real)
                implementation(projects.features.songs.detail.real)
                implementation(projects.features.favorites.real)
                implementation(projects.features.setlists.real)
                implementation(projects.features.difficulty.list.real)
                implementation(projects.features.difficulty.values.real)
                implementation(projects.features.tags.list.real)
                implementation(projects.features.tags.values.real)
                implementation(projects.features.tags.songs.real)
                implementation(projects.features.menu.real)
                implementation(projects.features.updates.real)
                implementation(projects.features.offline.content.real)
                implementation(projects.features.offline.updates.real)
                implementation(projects.features.parts.real)
                implementation(projects.features.search.real)
                implementation(projects.features.viewer.real)
            }
        }

        named("jvmTest") {
            dependencies {
                implementation(libs.junit4)
            }
        }
    }
}
