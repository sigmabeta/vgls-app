package com.vgleadsheets.wakelocks

import com.vgleadsheets.strings.VglsStringId
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.wakelocks.ActivityScreenOnSwitch
import net.sigmabeta.sage.wakelocks.ScreenOffSnackbar
import net.sigmabeta.sage.wakelocks.TimedWakeLockManager
import net.sigmabeta.sage.wakelocks.WakeLockManager

/**
 * SAGE's timed keep-screen-on lock, with the app's snackbar strings. RemasteredActivity binds itself
 * to the [ActivityScreenOnSwitch] at runtime, through ActivityGraph.bindActivity.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object WakeLockModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideScreenOnSwitch(): ActivityScreenOnSwitch = ActivityScreenOnSwitch()

    @Provides
    @SingleIn(AppScope::class)
    fun provideWakeLockManager(
        screenOnSwitch: ActivityScreenOnSwitch,
        eventDispatcher: EventDispatcher,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
        stringProvider: StringProvider,
    ): WakeLockManager = TimedWakeLockManager(
        screen = screenOnSwitch,
        eventDispatcher = eventDispatcher,
        coroutineScope = coroutineScope,
        dispatchers = dispatchers,
        stringProvider = stringProvider,
        snackbar = ScreenOffSnackbar(
            message = VglsStringId.SNACKBAR_SCREEN_OFF,
            keepOnLabel = VglsStringId.SNACKBAR_CTA_SCREEN_OFF,
        ),
    )
}
