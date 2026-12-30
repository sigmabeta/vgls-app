package com.vgleadsheets.remaster.home

import com.vgleadsheets.remaster.home.modules.MostPlaysComposerModule
import com.vgleadsheets.remaster.home.modules.MostPlaysGamesModule
import com.vgleadsheets.remaster.home.modules.MostPlaysSongsModule
import com.vgleadsheets.remaster.home.modules.MostPlaysTagValuesModule
import com.vgleadsheets.remaster.home.modules.MostSongsComposersModule
import com.vgleadsheets.remaster.home.modules.MostSongsGamesModule
import com.vgleadsheets.remaster.home.modules.NeverPlayedSongModule
import com.vgleadsheets.remaster.home.modules.NotifModule
import com.vgleadsheets.remaster.home.modules.RecentSongsModule
import com.vgleadsheets.remaster.home.modules.RngModule
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.list.DelayManager

/**
 * The Home screen's sections, in the order they show, for every app graph. Each module is
 * started in the app scope the first time Home asks for the list.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object HomeModuleBindings {
    @Provides
    @SingleIn(AppScope::class)
    @Suppress("LongParameterList")
    fun provideHomeModuleProvider(
        notifModule: NotifModule,
        mostSongsGamesModule: MostSongsGamesModule,
        mostSongsComposersModule: MostSongsComposersModule,
        neverPlayedSongModule: NeverPlayedSongModule,
        mostPlaysTagValuesModule: MostPlaysTagValuesModule,
        mostPlaysGamesModule: MostPlaysGamesModule,
        mostPlaysComposerModule: MostPlaysComposerModule,
        mostPlaysSongsModule: MostPlaysSongsModule,
        recentSongsModule: RecentSongsModule,
        rngModule: RngModule,
        dispatchers: SageDispatchers,
        coroutineScope: CoroutineScope,
        delayManager: DelayManager,
    ): HomeModuleProvider = object : HomeModuleProvider {
        override val modules by lazy {
            val list = listOf(
                notifModule,
                neverPlayedSongModule,
                mostSongsGamesModule,
                mostSongsComposersModule,
                recentSongsModule,
                mostPlaysTagValuesModule,
                mostPlaysSongsModule,
                mostPlaysGamesModule,
                mostPlaysComposerModule,
                rngModule,
            )

            list.map { it.startedIn(coroutineScope, dispatchers, delayManager) }
        }
    }
}
