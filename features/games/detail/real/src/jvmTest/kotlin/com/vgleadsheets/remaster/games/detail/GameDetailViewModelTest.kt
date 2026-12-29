package com.vgleadsheets.remaster.games.detail

import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.DbStatisticsDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.FavoriteComposerDataSource
import com.vgleadsheets.database.source.FavoriteGameDataSource
import com.vgleadsheets.database.source.FavoriteSongDataSource
import com.vgleadsheets.database.source.OfflineComposerDataSource
import com.vgleadsheets.database.source.OfflineGameDataSource
import com.vgleadsheets.database.source.OfflineSongDataSource
import com.vgleadsheets.database.source.OfflineUpdateResultDataSource
import com.vgleadsheets.model.Game
import com.vgleadsheets.repository.RealComposerRepository
import com.vgleadsheets.repository.RealFavoriteRepository
import com.vgleadsheets.repository.RealGameRepository
import com.vgleadsheets.repository.RealOfflineRepository
import com.vgleadsheets.repository.RealSongRepository
import com.vgleadsheets.telemetry.RealCatalogTelemetry
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.analytics.http.TelemetryValue
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.FakeTelemetry
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.time.TimeProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class GameDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val telemetry = FakeTelemetry()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(game: Flow<Game>): GameDetailViewModel {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        val nothing: (String) -> Any? = { emptyFlow<Nothing>() }
        val games = stub<GameDataSource>("getOneById" to { game }, fallback = nothing)
        val songs = stub<SongDataSource>(fallback = nothing)
        val composers = stub<ComposerDataSource>(fallback = nothing)
        return GameDetailViewModel(
            idArg = GAME_ID,
            stringProvider = FakeStringProvider.ids(),
            hatchet = RecordingHatchet(),
            dispatchers = dispatchers,
            delayManager = object : DelayManager {
                override fun shouldDelay() = false
            },
            eventDispatcher = object : EventDispatcher {
                override val sendEvent: (SageEvent) -> Unit = {}

                override fun addEventSink(sink: EventSink) = Unit

                override fun removeEventSink(sink: EventSink) = Unit
            },
            showDebugProvider = ShowDebugProvider(DebugSettingsManager(FakeStorage()), backgroundScope, dispatchers),
            songRepository = RealSongRepository(songs, stub(fallback = nothing), stub(fallback = nothing)),
            gameRepository = RealGameRepository(games),
            composerRepository = RealComposerRepository(composers),
            favoriteRepository = RealFavoriteRepository(
                songs,
                games,
                composers,
                stub<FavoriteSongDataSource>(fallback = nothing),
                stub<FavoriteGameDataSource>(fallback = nothing),
                stub<FavoriteComposerDataSource>(fallback = nothing),
                songCatalogChanges = flowOf(0L),
                gameCatalogChanges = flowOf(0L),
                composerCatalogChanges = flowOf(0L),
            ),
            offlineRepository = RealOfflineRepository(
                songs,
                composers,
                games,
                stub<OfflineSongDataSource>(fallback = nothing),
                stub<OfflineComposerDataSource>(fallback = nothing),
                stub<OfflineGameDataSource>(fallback = nothing),
                stub<OfflineUpdateResultDataSource>(fallback = nothing),
                stub<DbStatisticsDataSource>(fallback = nothing),
                stub<TimeProvider>(fallback = nothing),
                songCatalogChanges = flowOf(0L),
                composerCatalogChanges = flowOf(0L),
                gameCatalogChanges = flowOf(0L),
            ),
            telemetry = telemetry,
            catalogTelemetry = RealCatalogTelemetry(telemetry),
        )
    }

    @Test
    fun `a failure loading the game is shown as an error`() = runTest(dispatcher) {
        val failure = IllegalStateException("disk")
        val viewModel = viewModel(flow { throw failure })

        advanceUntilIdle()

        val state = assertIs<LCE.Error>(viewModel.state.value.game)
        assertSame(failure, state.error)
    }

    @Test
    fun `a cancellation while loading the game is not shown as an error`() = runTest(dispatcher) {
        val viewModel = viewModel(flow { throw CancellationException("source closed") })

        advanceUntilIdle()

        assertIs<LCE.Loading>(viewModel.state.value.game)
    }

    @Test
    fun `a game loaded again is one game_view, with its public id and name`() = runTest(dispatcher) {
        val games = MutableStateFlow(game(sheetsPlayed = 0))
        viewModel(games)
        advanceUntilIdle()

        games.value = game(sheetsPlayed = 1)
        advanceUntilIdle()

        val event = (telemetry.calls.single() as FakeTelemetry.Call.Recorded).event
        assertEquals("game_view", event.name)
        assertEquals(
            mapOf("game_id" to TelemetryValue.Integer(GAME_ID), "game_name" to TelemetryValue.Text("Quest")),
            event.attributes,
        )
    }

    private fun game(sheetsPlayed: Int) = Game(
        id = GAME_ID,
        name = "Quest",
        songs = null,
        hasVocalSongs = false,
        songCount = 1,
        photoUrl = null,
        sheetsPlayed = sheetsPlayed,
        isFavorite = false,
        isAvailableOffline = false,
    )

    private companion object {
        const val GAME_ID = 7L
    }
}
