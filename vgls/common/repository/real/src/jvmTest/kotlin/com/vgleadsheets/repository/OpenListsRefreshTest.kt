package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.database.source.ComposerPlayCountDataSource
import com.vgleadsheets.database.source.FavoriteComposerDataSource
import com.vgleadsheets.database.source.FavoriteGameDataSource
import com.vgleadsheets.database.source.FavoriteSongDataSource
import com.vgleadsheets.database.source.GamePlayCountDataSource
import com.vgleadsheets.database.source.OfflineComposerDataSource
import com.vgleadsheets.database.source.OfflineGameDataSource
import com.vgleadsheets.database.source.OfflineSongDataSource
import com.vgleadsheets.database.source.SongHistoryDataSource
import com.vgleadsheets.database.source.SongPlayCountDataSource
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.ComposerPlayCount
import com.vgleadsheets.model.history.Favorite
import com.vgleadsheets.model.history.GamePlayCount
import com.vgleadsheets.model.history.Offline
import com.vgleadsheets.model.history.SongHistoryEntry
import com.vgleadsheets.model.history.SongPlayCount
import com.vgleadsheets.repository.history.RealSongHistoryRepository
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Lists built from user tables and catalog rows when a catalog update removes and brings back a row:
 * an open list resolves the rows again, and a write that leaves the list alone emits nothing new.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OpenListsRefreshTest {
    private val songChanges = MutableSharedFlow<Long>(replay = 1, extraBufferCapacity = 16)
    private val gameChanges = MutableSharedFlow<Long>(replay = 1, extraBufferCapacity = 16)
    private val composerChanges = MutableSharedFlow<Long>(replay = 1, extraBufferCapacity = 16)

    init {
        songChanges.tryEmit(HIGHEST_ID)
        gameChanges.tryEmit(HIGHEST_ID)
        composerChanges.tryEmit(HIGHEST_ID)
    }

    @Test
    fun favoriteSongsPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = songs(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        favorites(rows).getAllSongs()
            .onEach { seen += it.map(Song::id) }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = song(2)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun favoriteGamesPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = games(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        favorites(gameRows = rows).getAllGames()
            .onEach { seen += it.map(Game::id) }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        gameChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = game(2)
        gameChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun favoriteComposersPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = composers(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        favorites(composerRows = rows).getAllComposers()
            .onEach { seen += it.map(Composer::id) }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        composerChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = composer(2)
        composerChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun offlineSongsPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = songs(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        offline(songRows = rows).getAllSongs()
            .onEach { seen += it.map(Song::id) }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = song(2)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun offlineGamesPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = games(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        offline(gameRows = rows).getAllGames()
            .onEach { seen += it.map(Game::id) }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        gameChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = game(2)
        gameChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun offlineComposersPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = composers(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        offline(composerRows = rows).getAllComposers()
            .onEach { seen += it.map(Composer::id) }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        composerChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = composer(2)
        composerChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun offlineGameSongsPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = songs(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        offline(songRows = rows).getAllGameSongs()
            .onEach { seen += it.map(Song::id) }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = song(2)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun offlineComposerSongsPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = songs(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        offline(songRows = rows).getAllComposerSongs()
            .onEach { seen += it.map(Song::id) }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = song(2)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun mostPlayedGamesPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = games(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        history(gameRows = rows).getMostPlaysGames()
            .onEach { seen += it.map { (_, game) -> game.id } }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        gameChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = game(2)
        gameChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun mostPlayedComposersPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = composers(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        history(composerRows = rows).getMostPlaysComposers()
            .onEach { seen += it.map { (_, composer) -> composer.id } }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        composerChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = composer(2)
        composerChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun mostPlayedSongsPickUpARowThatReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = songs(1, 2, 3).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        history(songRows = rows).getMostPlaysSongs()
            .onEach { seen += it.map { (_, song) -> song.id } }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = song(2)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(ALL_THREE, seen)
    }

    @Test
    fun recentSongsFillAGapWhenARowReturns() = runTest(UnconfinedTestDispatcher()) {
        val rows = songs(1, 2, 3, 4, 5, 6).toMutableMap()
        val seen = mutableListOf<List<Long>>()
        history(songRows = rows).getRecentSongs()
            .onEach { seen += it.map { (_, song) -> song.id } }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        rows.remove(2L)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()
        rows[2L] = song(2)
        songChanges.emit(HIGHEST_ID)
        advanceUntilIdle()

        assertEquals(
            listOf(
                listOf(1L, 2L, 3L, 4L, 5L),
                listOf(1L, 3L, 4L, 5L, 6L),
                listOf(1L, 2L, 3L, 4L, 5L),
            ),
            seen,
        )
    }

    @Test
    fun catalogWritesThatLeaveTheListAloneEmitNothingNew() = runTest(UnconfinedTestDispatcher()) {
        val seen = mutableListOf<List<Long>>()
        favorites().getAllSongs()
            .onEach { seen += it.map(Song::id) }
            .launchIn(backgroundScope)
        advanceUntilIdle()

        repeat(20) { songChanges.emit(HIGHEST_ID) }
        advanceUntilIdle()

        assertEquals(listOf(listOf(1L, 2L, 3L)), seen)
    }

    private fun favorites(
        songRows: MutableMap<Long, Song> = songs(1, 2, 3).toMutableMap(),
        gameRows: MutableMap<Long, Game> = games(1, 2, 3).toMutableMap(),
        composerRows: MutableMap<Long, Composer> = composers(1, 2, 3).toMutableMap(),
    ) = RealFavoriteRepository(
        songDataSource = catalogOf(songRows),
        gameDataSource = catalogOf(gameRows),
        composerDataSource = catalogOf(composerRows),
        favoriteSongDataSource = stub<FavoriteSongDataSource>("getAll" to { flowOf(FAVORITES) }),
        favoriteGameDataSource = stub<FavoriteGameDataSource>("getAll" to { flowOf(FAVORITES) }),
        favoriteComposerDataSource = stub<FavoriteComposerDataSource>("getAll" to { flowOf(FAVORITES) }),
        songCatalogChanges = songChanges,
        gameCatalogChanges = gameChanges,
        composerCatalogChanges = composerChanges,
    )

    private fun offline(
        songRows: MutableMap<Long, Song> = songs(1, 2, 3).toMutableMap(),
        gameRows: MutableMap<Long, Game> = games(1, 2, 3).toMutableMap(),
        composerRows: MutableMap<Long, Composer> = composers(1, 2, 3).toMutableMap(),
    ) = RealOfflineRepository(
        songDataSource = songCatalog(songRows),
        composerDataSource = catalogOf(composerRows),
        gameDataSource = catalogOf(gameRows),
        offlineSongDataSource = stub<OfflineSongDataSource>("getAll" to { flowOf(OFFLINES) }),
        offlineGameDataSource = stub<OfflineGameDataSource>("getAll" to { flowOf(OFFLINES) }),
        offlineComposerDataSource = stub<OfflineComposerDataSource>("getAll" to { flowOf(OFFLINES) }),
        offlineUpdateResultDataSource = stub(),
        dbStatisticsDataSource = stub(),
        threeTenTime = stub(),
        songCatalogChanges = songChanges,
        composerCatalogChanges = composerChanges,
        gameCatalogChanges = gameChanges,
    )

    private fun history(
        songRows: MutableMap<Long, Song> = songs(1, 2, 3, 4, 5, 6).toMutableMap(),
        gameRows: MutableMap<Long, Game> = games(1, 2, 3).toMutableMap(),
        composerRows: MutableMap<Long, Composer> = composers(1, 2, 3).toMutableMap(),
    ) = RealSongHistoryRepository(
        songHistoryDataSource = stub<SongHistoryDataSource>(
            "getRecentSongs" to { flowOf((1L..6L).map { SongHistoryEntry(it, 0, it) }) },
        ),
        gamePlayCountDataSource = stub<GamePlayCountDataSource>(
            "getMostPlays" to { flowOf(listOf(1L, 2L, 3L).map { GamePlayCount(it, 1, 0) }) },
        ),
        composerPlayCountDataSource = stub<ComposerPlayCountDataSource>(
            "getMostPlays" to { flowOf(listOf(1L, 2L, 3L).map { ComposerPlayCount(it, 1, 0) }) },
        ),
        songPlayCountDataSource = stub<SongPlayCountDataSource>(
            "getMostPlays" to { flowOf(listOf(1L, 2L, 3L).map { SongPlayCount(it, 1, 0) }) },
        ),
        tagValuePlayCountDataSource = stub(),
        gameDataSource = catalogOf(gameRows),
        composerDataSource = catalogOf(composerRows),
        tagValueDataSource = stub<TagValueDataSource>(),
        songDataSource = catalogOf(songRows),
        coroutineScope = CoroutineScope(EmptyCoroutineContext),
        dispatchers = SageDispatchers(
            Dispatchers.Unconfined,
            Dispatchers.Unconfined,
            Dispatchers.Unconfined,
            Dispatchers.Unconfined,
        ),
        hatchet = RecordingHatchet(),
        songCatalogChanges = songChanges,
        gameCatalogChanges = gameChanges,
        composerCatalogChanges = composerChanges,
    )

    private fun songCatalog(rows: MutableMap<Long, Song>) = catalogOf<SongDataSource, Song>(
        rows,
        "getSongsForGameSync" to { args ->
            rows.values.filter { it.gameId == args[0] as Long }.sortedBy { it.id }
        },
        "getSongsForComposerSync" to { args ->
            if (args[0] as Long == 1L) rows.values.sortedBy { it.id } else emptyList()
        },
    )

    private fun song(id: Long) = songs(id).getValue(id)

    private fun game(id: Long) = games(id).getValue(id)

    private fun composer(id: Long) = composers(id).getValue(id)

    private companion object {
        const val HIGHEST_ID = 3L
        val FAVORITES = listOf(1L, 2L, 3L).map(::Favorite)
        val OFFLINES = listOf(1L, 2L, 3L).map(::Offline)
        val ALL_THREE = listOf(
            listOf(1L, 2L, 3L),
            listOf(1L, 3L),
            listOf(1L, 2L, 3L),
        )
    }
}
