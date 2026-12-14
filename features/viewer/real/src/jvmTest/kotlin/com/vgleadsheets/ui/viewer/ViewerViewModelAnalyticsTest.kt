package com.vgleadsheets.ui.viewer

import com.vgleadsheets.analytics.RecordingVglsAnalytics
import com.vgleadsheets.analytics.RecordingVglsAnalytics.CustomEvent
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongAliasDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.database.source.AlternateSettingDataSource
import com.vgleadsheets.database.source.ComposerPlayCountDataSource
import com.vgleadsheets.database.source.GamePlayCountDataSource
import com.vgleadsheets.database.source.SongHistoryDataSource
import com.vgleadsheets.database.source.SongPlayCountDataSource
import com.vgleadsheets.database.source.TagValuePlayCountDataSource
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.settings.part.SelectedPartManager
import com.vgleadsheets.testing.stub
import com.vgleadsheets.timers.TimerScale
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.wakelocks.WakeLockManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.environment.AppEnvironment
import net.sigmabeta.sage.settings.environment.EnvironmentManager
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ViewerViewModelAnalyticsTest {
    private val dispatcher = StandardTestDispatcher()
    private val analytics = RecordingVglsAnalytics()
    private val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(entries: List<SetlistEntry>): ViewerViewModel {
        val nothing: (String) -> Any? = { emptyFlow<Nothing>() }
        val storage = FakeStorage()
        val environment = object : AppEnvironment {
            override val url: String? = null
        }
        return ViewerViewModel(
            stringProvider = FakeStringProvider.ids(),
            songRepository = SongRepository(
                songDataSource = stub<SongDataSource>(fallback = nothing),
                songAliasDataSource = stub<SongAliasDataSource>(fallback = nothing),
                alternateSettingDataSource = stub<AlternateSettingDataSource>(
                    "isAlternateSelected" to { flowOf(false) },
                    fallback = nothing,
                ),
            ),
            setlistRepository = FakeSetlistRepository(entries),
            sheetRetention = stub<SheetRetention>(
                "getRetained" to { emptyFlow<List<Any>>() },
                "getUpdatesLanded" to { emptyFlow<Long>() },
                fallback = nothing,
            ),
            songHistoryRepository = SongHistoryRepository(
                songHistoryDataSource = stub<SongHistoryDataSource>(fallback = nothing),
                gamePlayCountDataSource = stub<GamePlayCountDataSource>(fallback = nothing),
                composerPlayCountDataSource = stub<ComposerPlayCountDataSource>(fallback = nothing),
                songPlayCountDataSource = stub<SongPlayCountDataSource>(fallback = nothing),
                tagValuePlayCountDataSource = stub<TagValuePlayCountDataSource>(fallback = nothing),
                gameDataSource = stub<GameDataSource>(fallback = nothing),
                composerDataSource = stub<ComposerDataSource>(fallback = nothing),
                tagValueDataSource = stub<TagValueDataSource>(fallback = nothing),
                songDataSource = stub<SongDataSource>(fallback = nothing),
                coroutineScope = backgroundScope,
                dispatchers = dispatchers,
                hatchet = RecordingHatchet(),
            ),
            urlInfoProvider = UrlInfoProvider(
                environmentManager = EnvironmentManager(storage, listOf(environment), environment),
                partManager = SelectedPartManager(storage),
                debugSettingsManager = DebugSettingsManager(storage),
                coroutineScope = backgroundScope,
                dispatchers = dispatchers,
            ),
            generalSettingsManager = GeneralSettingsManager(storage),
            sheetScrollManager = SheetScrollManager(storage),
            wakeLockManager = object : WakeLockManager {
                override fun keepScreenOn() = Unit
                override fun allowScreenOff() = Unit
            },
            timerScale = TimerScale.Identity,
            hatchet = RecordingHatchet(),
            analytics = analytics,
            dispatchers = dispatchers,
            delayManager = object : DelayManager {
                override fun shouldDelay() = false
            },
            eventDispatcher = RecordingEventDispatcher(),
            showDebugProvider = ShowDebugProvider(DebugSettingsManager(storage), backgroundScope, dispatchers),
            args = ViewerArgs.InSetlist(SETLIST_ID, FIRST_ENTRY_ID),
        )
    }

    @Test
    fun `skipping a failed Sheet in the Setlist reader logs setlist_skip`() = runTest(dispatcher) {
        val viewModel = viewModel(entries())
        runCurrent()

        viewModel.sendAction(Action.SkipEntry(FIRST_ENTRY_ID))
        runCurrent()

        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistSkip), analytics.customEvents.toList())
        assertEquals(setOf(FIRST_ENTRY_ID), viewModel.uiState.value.setlist?.skipped)
    }

    @Test
    fun `skipping an entry that is not readable logs no Setlist event`() = runTest(dispatcher) {
        val viewModel = viewModel(entries())
        runCurrent()

        viewModel.sendAction(Action.SkipEntry(UNKNOWN_ENTRY_ID))
        runCurrent()

        assertTrue(analytics.customEvents.isEmpty())
    }

    private fun entries() = listOf(
        SetlistEntry(FIRST_ENTRY_ID, FIRST_SONG_ID, position = 0, song = song(FIRST_SONG_ID)),
        SetlistEntry(SECOND_ENTRY_ID, SECOND_SONG_ID, position = 1, song = song(SECOND_SONG_ID)),
    )

    private fun song(id: Long) = Song(
        id = id,
        name = "Song $id",
        filename = "Game - Song $id",
        gameId = 2L,
        gameName = "Game",
        game = null,
        hasVocals = false,
        pageCount = 2,
        altPageCount = 0,
        lyricPageCount = 0,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0L,
        lastDownloaded = 0L,
    )

    private class FakeSetlistRepository(private val entries: List<SetlistEntry>) : SetlistRepository {
        override fun getAll(): Flow<List<Setlist>> = flowOf(emptyList())

        override fun getSetlist(id: Long): Flow<Setlist?> = flowOf(null)

        override fun getEntries(setlistId: Long): Flow<List<SetlistEntry>> = MutableStateFlow(entries)

        override suspend fun createSetlist(defaultName: (Int) -> String): Long = error("unused")

        override suspend fun createSetlistWithSong(songId: Long, defaultName: (Int) -> String): Setlist =
            error("unused")

        override suspend fun addEntry(setlistId: Long, songId: Long) = Unit

        override suspend fun rename(id: Long, name: String) = Unit

        override suspend fun reorderEntries(setlistId: Long, entryIdsInOrder: List<Long>) = Unit

        override suspend fun removeEntry(setlistId: Long, entryId: Long) = Unit

        override suspend fun delete(id: Long) = Unit
    }

    private class RecordingEventDispatcher : EventDispatcher {
        val events: MutableList<SageEvent> = mutableListOf()
        override val sendEvent: (SageEvent) -> Unit = { events += it }
        override fun addEventSink(sink: EventSink) = Unit
        override fun removeEventSink(sink: EventSink) = Unit
    }

    private companion object {
        const val SETLIST_ID = 1L
        const val FIRST_ENTRY_ID = 10L
        const val SECOND_ENTRY_ID = 11L
        const val UNKNOWN_ENTRY_ID = 99L
        const val FIRST_SONG_ID = 100L
        const val SECOND_SONG_ID = 101L
    }
}
