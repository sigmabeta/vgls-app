import com.android.build.api.dsl.KotlinMultiplatformAndroidDeviceTestCompilation
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.kotlin.gradle.plugin.KotlinDependencyHandler
import java.time.Duration

plugins {
    alias(libs.plugins.sage.kmp)
    // SAGE's UI-test rails: the specs in src/jvmTest run on the desktop JVM (jvmTest) and are mirrored
    // onto the device (androidDeviceTest), with the compose-test and instrumentation dependencies.
    alias(libs.plugins.sage.compose.uitest)
    // The test graph is a Metro @DependencyGraph declared in the test source sets.
    alias(libs.plugins.metro)
}

/**
 * The switch that scales the app's real-time UI timers for the UI specs: `-Pvgls.uitest.timerScale=0.04`
 * on the desktop JVM (passed as a system property) and on a device (passed as an instrumentation
 * argument). On the desktop unset means 1.0; on a device unset means [defaultDeviceTimerScale].
 * The scales differ, so a scaled run is never served the unscaled task's result.
 */
abstract class TimerScaleArgument : CommandLineArgumentProvider {
    @get:Input
    @get:Optional
    abstract val timerScale: Property<String>

    override fun asArguments(): List<String> =
        timerScale.orNull?.let { listOf("-D$ARGUMENT_NAME=$it") }.orEmpty()

    companion object {
        const val ARGUMENT_NAME = "vgls.uitest.timerScale"
    }
}

/**
 * The timer scale a device run uses when the property is unset: device runs repeat the specs the
 * desktop already runs with real timers, so they default to faster timers. An explicit property still
 * wins, so `-Pvgls.uitest.timerScale=1.0` gives a phone real timers.
 */
val defaultDeviceTimerScale = "0.04"

val timerScaleProperty = TimerScaleArgument.ARGUMENT_NAME
val timerScale = providers.gradleProperty(timerScaleProperty).map(String::trim).orNull?.takeIf(String::isNotEmpty)
if (timerScale != null) {
    val factor = timerScale.toDoubleOrNull()
    require(factor != null && factor.isFinite() && factor > 0.0) {
        "$timerScaleProperty must be a positive number, was '$timerScale'"
    }
}

// What the test graph needs to host the real shell: every screen's ViewModel (through the scaffold and
// the feature modules), the VGLS data layer over a fake API, and the leaf bindings the apps otherwise
// provide. The two test trees cannot depend on each other, so both get the same list.
val harnessDependencies: KotlinDependencyHandler.() -> Unit = {
    implementation(libs.sage.testing.uitestHarness)
    implementation(libs.sage.testing.testSupport)

    // --- The shell and its screens (enumerated so Metro aggregates their @ContributesIntoMap VMs) ---
    implementation(projects.vgls.common.scaffold.real)
    implementation(projects.vgls.common.nav.real)
    implementation(projects.vgls.common.licenses.real)
    implementation(projects.vgls.common.viewmodel.base.real)
    implementation(projects.vgls.common.viewmodel.real)
    implementation(projects.vgls.common.ui.components.api)
    implementation(projects.vgls.common.ui.list.api)
    implementation(projects.features.browse.real)
    implementation(projects.features.composers.detail.real)
    implementation(projects.features.composers.list.real)
    implementation(projects.features.difficulty.list.real)
    implementation(projects.features.difficulty.values.real)
    implementation(projects.features.favorites.real)
    implementation(projects.features.setlists.real)
    implementation(projects.features.games.detail.real)
    implementation(projects.features.games.list.real)
    implementation(projects.features.home.real)
    implementation(projects.features.menu.real)
    implementation(projects.features.offline.content.real)
    implementation(projects.features.offline.updates.real)
    implementation(projects.features.parts.real)
    implementation(projects.features.search.real)
    implementation(projects.features.songs.detail.real)
    implementation(projects.features.songs.list.real)
    implementation(projects.features.tags.list.real)
    implementation(projects.features.tags.songs.real)
    implementation(projects.features.tags.values.real)
    implementation(projects.features.updates.real)
    implementation(projects.features.viewer.real)
    implementation(projects.features.topbar.real)

    // --- The data layer, over the fake API ---
    implementation(projects.vgls.common.repository.api)
    implementation(projects.vgls.common.repository.real)
    implementation(projects.vgls.common.repository.di)
    implementation(projects.vgls.common.conversion.di)
    implementation(projects.vgls.common.database.di)
    implementation(projects.vgls.common.database.api)
    implementation(projects.vgls.common.network.api)
    implementation(projects.vgls.common.network.fake)
    implementation(projects.vgls.common.downloader.api)
    implementation(projects.vgls.common.downloader.fake)
    // The real Sheet store, over the harness's controllable PDF server.
    implementation(projects.vgls.common.downloader.real)
    implementation(libs.okio)
    // The viewer's sheet decoder seam, which the harness fills with flat-colour Pages.
    implementation(projects.vgls.common.pdf.api)
    implementation(projects.vgls.common.timers.api)
    implementation(libs.sage.common.pdf)
    implementation(projects.vgls.common.nav.api)
    implementation(projects.vgls.common.model.api)
    implementation(projects.vgls.common.offline.real)
    implementation(projects.vgls.common.offline.di)
    implementation(projects.vgls.common.environment.api)
    implementation(projects.vgls.common.urlinfo.real)
    implementation(projects.vgls.common.versions.real)
    implementation(projects.vgls.common.notif.api)
    implementation(projects.vgls.common.appcomm.real)
    implementation(projects.vgls.common.settings.display.real)
    implementation(projects.vgls.common.settings.part.real)
    implementation(projects.vgls.common.strings.api)
    implementation(projects.vgls.common.wakelocks.fake)
    // Telemetry, over an in-memory queue and Ktor's mock engine.
    implementation(projects.vgls.common.telemetry.di)
    implementation(libs.ktor.client.mock)
    implementation(libs.okio.fakefilesystem)
    implementation(libs.room.runtime)

    // --- SAGE ---
    implementation(libs.sage.common.di)
    implementation(libs.sage.common.appinfo)
    implementation(libs.sage.common.time)
    implementation(libs.sage.common.events)
    implementation(libs.sage.common.debug)
    implementation(libs.sage.common.logging)
    implementation(libs.sage.common.analytics)
    implementation(libs.sage.common.appcomm)
    implementation(libs.sage.common.coroutines)
    implementation(libs.sage.common.coroutines.bindings)
    implementation(libs.sage.common.viewmodel.factory)
    implementation(libs.sage.common.connectivity)
    implementation(libs.sage.common.storage.common)
    implementation(libs.sage.common.settings.general)
    implementation(libs.sage.common.ui.strings)
    implementation(libs.sage.common.ui.perfCompose)
    implementation(libs.sage.common.ui.components)
    implementation(libs.sage.common.ui.navScaffold)
    // The Sheet's paper, for the paper spec.
    implementation(libs.sage.common.ui.pagePaper)
    implementation(libs.sage.common.ui.settingsScreen)
    // The list every list screen draws, for the Home opening spec.
    implementation(libs.sage.common.ui.listScreens)
    implementation(libs.sage.common.list)

    implementation(libs.metrox.viewmodel)
    implementation(libs.metrox.viewmodel.compose)
    implementation(libs.coil.kt.core)
    // SingletonImageLoader, which the shell's images resolve through.
    implementation(libs.coil.kt.meta)
    implementation(libs.kotlinx.coroutines.core)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.uitest"
    }

    sourceSets {
        named("jvmTest") {
            // Desktop-only harness parts (the Room driver, Swing's Main dispatcher), not mirrored onto the device.
            kotlin.srcDir("src/jvmTest/desktop")
            dependencies {
                harnessDependencies()
                implementation(kotlin("test"))
                implementation(libs.sqlite.bundled)
                // Dispatchers.Main, which the ViewModels post to, as the desktop app has it.
                implementation(libs.kotlinx.coroutines.swing)
            }
        }

        named("androidDeviceTest") {
            dependencies {
                harnessDependencies()
                // The app's own screen-on lock and the window's insets, for ViewerWindowDeviceTest.
                implementation(projects.vgls.android.wakelocks.di)
                implementation(libs.androidx.core.ktx)
            }
        }
    }

    targets.withType(KotlinMultiplatformAndroidLibraryTarget::class.java).configureEach {
        compilations.withType(KotlinMultiplatformAndroidDeviceTestCompilation::class.java).configureEach {
            instrumentationRunnerArguments[timerScaleProperty] = timerScale ?: defaultDeviceTimerScale
        }
    }
}

// A spec that never settles fails the build instead of holding the build lane.
val timerScaleArgument = objects.newInstance<TimerScaleArgument>()
timerScale?.let(timerScaleArgument.timerScale::set)
tasks.withType<Test>().named { it == "jvmTest" }.configureEach {
    timeout.set(Duration.ofMinutes(15))
    jvmArgumentProviders.add(timerScaleArgument)
    // A scaled run is the same task as the unscaled one (verify.sh runs both, one after the other),
    // so it writes its results, report and failure screenshots beside the unscaled run's, not over them.
    if (timerScale != null) {
        reports.html.outputLocation.set(layout.buildDirectory.dir("reports/tests/jvmTestScaled"))
        reports.junitXml.outputLocation.set(layout.buildDirectory.dir("test-results-scaled/jvmTest"))
        binaryResultsDirectory.set(layout.buildDirectory.dir("test-results-scaled/jvmTest/binary"))
        jvmArgumentProviders.filterIsInstance<SageUiTestArguments>().forEach {
            it.artifactDir.set(layout.buildDirectory.dir("uitest-failures-scaled"))
        }
    }
}
