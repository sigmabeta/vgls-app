package com.vgleadsheets.remaster

import android.app.Activity
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import net.sigmabeta.sage.debug.ListItemOverlayProvider
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource
import net.sigmabeta.sage.telemetry.ScreenViewRecorder
import net.sigmabeta.sage.ui.StringProvider

/**
 * Narrow accessor surface the [RemasteredActivity] reads off the `Application`. Because the Activity
 * lives in this library module (not the `:app` module that owns the Metro `VglsAppGraph`), it can't
 * reference the graph directly — so `VglsApplication` implements this interface and the Activity does
 * `application as ActivityGraph`. This is the Metro replacement for Hilt's `@AndroidEntryPoint`
 * member injection.
 */
interface ActivityGraph {
    val hatchet: Hatchet
    val activityDependencyInitializer: ActivityDependencyInitializer

    /** Provided at the Compose root as `LocalSheetDecoderSource`, for the viewer. */
    val sheetDecoderSource: DocumentRegionDecoderSource

    /** Handed to `ProvideVglsRenderers` at the Compose root so composables resolve `text()`. */
    val stringProvider: StringProvider

    /** Collected at the Compose root for the list-item debug overlay. */
    val listItemOverlayProvider: ListItemOverlayProvider

    /** Records in Telemetry which screens are shown; the shell feeds it. */
    val screenViewRecorder: ScreenViewRecorder

    /** Backs `metroViewModel()` / `assistedMetroViewModel()` in composition and `by viewModels { }`. */
    val metroViewModelFactory: MetroViewModelFactory

    /** True only in the benchmark build, which reports each Activity fully drawn on its first content. */
    val firstContentEnabled: Boolean

    /** Bind/unbind the current Activity, whose window the app-wide wake-lock manager keeps the screen on with. */
    fun bindActivity(activity: Activity)
    fun unbindActivity(activity: Activity)
}
