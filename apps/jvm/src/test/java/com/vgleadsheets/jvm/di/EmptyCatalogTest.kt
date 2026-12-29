package com.vgleadsheets.jvm.di

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.vgleadsheets.conversion.android.converter.ComposerConverter
import com.vgleadsheets.conversion.android.converter.GameConverter
import com.vgleadsheets.conversion.android.converter.SongConverter
import com.vgleadsheets.conversion.android.datasource.ComposerAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.GameAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.SongAndroidDataSource
import com.vgleadsheets.database.android.VglsDatabase
import com.vgleadsheets.database.android.enitity.ComposerEntity
import com.vgleadsheets.database.android.enitity.GameEntity
import com.vgleadsheets.database.android.enitity.SongEntity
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
import com.vgleadsheets.model.history.ComposerPlayCount
import com.vgleadsheets.model.history.Favorite
import com.vgleadsheets.model.history.GamePlayCount
import com.vgleadsheets.model.history.Offline
import com.vgleadsheets.model.history.SongHistoryEntry
import com.vgleadsheets.model.history.SongPlayCount
import com.vgleadsheets.repository.RealFavoriteRepository
import com.vgleadsheets.repository.RealOfflineRepository
import com.vgleadsheets.repository.RealRandomRepository
import com.vgleadsheets.repository.history.RealSongHistoryRepository
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.time.TimeProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.coroutines.EmptyCoroutineContext

/** The app's repositories over real Room databases before the first catalog update has filled them. */
class EmptyCatalogTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun favoriteGamesStartEmptyAndPickUpAnInsertedRow() = withEmptyCatalog { catalog, data ->
        assertEmptyThenInserted(
            flow = data.favorites.getAllGames(),
            id = { it.id },
            insert = { catalog.gameDao().insert(listOf(GAME)) },
        )
    }

    @Test
    fun favoriteComposersStartEmptyAndPickUpAnInsertedRow() = withEmptyCatalog { catalog, data ->
        assertEmptyThenInserted(
            flow = data.favorites.getAllComposers(),
            id = { it.id },
            insert = { catalog.composerDao().insert(listOf(COMPOSER)) },
        )
    }

    @Test
    fun offlineGamesStartEmptyAndPickUpAnInsertedRow() = withEmptyCatalog { catalog, data ->
        assertEmptyThenInserted(
            flow = data.offline.getAllGames(),
            id = { it.id },
            insert = { catalog.gameDao().insert(listOf(GAME)) },
        )
    }

    @Test
    fun offlineComposersStartEmptyAndPickUpAnInsertedRow() = withEmptyCatalog { catalog, data ->
        assertEmptyThenInserted(
            flow = data.offline.getAllComposers(),
            id = { it.id },
            insert = { catalog.composerDao().insert(listOf(COMPOSER)) },
        )
    }

    @Test
    fun mostPlayedGamesStartEmptyAndPickUpAnInsertedRow() = withEmptyCatalog { catalog, data ->
        assertEmptyThenInserted(
            flow = data.history.getMostPlaysGames(),
            id = { it.second.id },
            insert = { catalog.gameDao().insert(listOf(GAME)) },
        )
    }

    @Test
    fun mostPlayedComposersStartEmptyAndPickUpAnInsertedRow() = withEmptyCatalog { catalog, data ->
        assertEmptyThenInserted(
            flow = data.history.getMostPlaysComposers(),
            id = { it.second.id },
            insert = { catalog.composerDao().insert(listOf(COMPOSER)) },
        )
    }

    @Test
    fun randomPickersCompleteWithoutEmittingOnAnEmptyCatalog() = withEmptyCatalog { _, data ->
        assertNull(withTimeout(TIMEOUT_MS) { data.random.getRandomSong(seed = 1).firstOrNull() })
        assertNull(withTimeout(TIMEOUT_MS) { data.random.getRandomGame(seed = 1).firstOrNull() })
        assertNull(withTimeout(TIMEOUT_MS) { data.random.getRandomComposer(seed = 1).firstOrNull() })
        assertEquals(emptyList<Any>(), withTimeout(TIMEOUT_MS) { data.random.getRandomSongs(3, seed = 1).first() })
    }

    @Test
    fun randomPickersStillReturnRowsFromAFilledCatalog() = withEmptyCatalog { catalog, data ->
        catalog.gameDao().insert((0L..2L).map { GAME.copy(id = it) })
        catalog.composerDao().insert((0L..2L).map { COMPOSER.copy(id = it) })
        catalog.songDao().insert((0L..2L).map { SONG.copy(id = it) })

        assertTrue(data.random.getRandomSong(seed = 1).first().id in 0L..1L)
        assertTrue(data.random.getRandomGame(seed = 1).first().id in 0L..1L)
        assertTrue(data.random.getRandomComposer(seed = 1).first().id in 0L..1L)
    }

    private suspend fun <T> assertEmptyThenInserted(
        flow: Flow<List<T>>,
        id: (T) -> Long,
        insert: suspend () -> Unit,
    ) = coroutineScope {
        val updates = Channel<List<Long>>(Channel.UNLIMITED)
        val collector = launch { flow.collect { updates.send(it.map(id)) } }
        try {
            assertEquals(emptyList<Long>(), withTimeout(TIMEOUT_MS) { updates.receive() })
            insert()
            assertEquals(listOf(1L), withTimeout(TIMEOUT_MS) { updates.receive() })
        } finally {
            collector.cancel()
        }
    }

    private fun withEmptyCatalog(
        block: suspend (VglsDatabase, Data) -> Unit,
    ) {
        val catalog = Room
            .databaseBuilder<VglsDatabase>(File(temp.root, "empty-catalog.db").path)
            .setDriver(BundledSQLiteDriver())
            .build()
        try {
            runBlocking { block(catalog, Data(catalog)) }
        } finally {
            catalog.close()
        }
    }

    private class Data(catalog: VglsDatabase) {
        private val songs = SongAndroidDataSource(SongConverter(), catalog.songDao())
        private val games = GameAndroidDataSource(GameConverter(), catalog.gameDao())
        private val composers = ComposerAndroidDataSource(ComposerConverter(), catalog.composerDao())

        val favorites = RealFavoriteRepository(
            songDataSource = songs,
            gameDataSource = games,
            composerDataSource = composers,
            favoriteSongDataSource = stub<FavoriteSongDataSource>("getAll" to { flowOf(FAVORITE) }),
            favoriteGameDataSource = stub<FavoriteGameDataSource>("getAll" to { flowOf(FAVORITE) }),
            favoriteComposerDataSource = stub<FavoriteComposerDataSource>("getAll" to { flowOf(FAVORITE) }),
            songCatalogChanges = songs.getHighestId(),
            gameCatalogChanges = games.getHighestId(),
            composerCatalogChanges = composers.getHighestId(),
        )

        val offline = RealOfflineRepository(
            songDataSource = songs,
            composerDataSource = composers,
            gameDataSource = games,
            offlineSongDataSource = stub<OfflineSongDataSource>("getAll" to { flowOf(emptyList<Offline>()) }),
            offlineComposerDataSource = stub<OfflineComposerDataSource>("getAll" to { flowOf(OFFLINE) }),
            offlineGameDataSource = stub<OfflineGameDataSource>("getAll" to { flowOf(OFFLINE) }),
            offlineUpdateResultDataSource = stub(),
            dbStatisticsDataSource = stub(),
            threeTenTime = stub<TimeProvider>(),
            songCatalogChanges = songs.getHighestId(),
            composerCatalogChanges = composers.getHighestId(),
            gameCatalogChanges = games.getHighestId(),
        )

        val history = RealSongHistoryRepository(
            songHistoryDataSource = stub<SongHistoryDataSource>(
                "getRecentSongs" to { flowOf(emptyList<SongHistoryEntry>()) },
            ),
            gamePlayCountDataSource = stub<GamePlayCountDataSource>(
                "getMostPlays" to { flowOf(listOf(GamePlayCount(1, 1, 0))) },
            ),
            composerPlayCountDataSource = stub<ComposerPlayCountDataSource>(
                "getMostPlays" to { flowOf(listOf(ComposerPlayCount(1, 1, 0))) },
            ),
            songPlayCountDataSource = stub<SongPlayCountDataSource>(
                "getMostPlays" to { flowOf(emptyList<SongPlayCount>()) },
            ),
            tagValuePlayCountDataSource = stub(),
            gameDataSource = games,
            composerDataSource = composers,
            tagValueDataSource = stub<TagValueDataSource>(),
            songDataSource = songs,
            coroutineScope = CoroutineScope(EmptyCoroutineContext),
            dispatchers = SageDispatchers(
                Dispatchers.Unconfined,
                Dispatchers.Unconfined,
                Dispatchers.Unconfined,
                Dispatchers.Unconfined,
            ),
            hatchet = RecordingHatchet(),
            songCatalogChanges = songs.getHighestId(),
            gameCatalogChanges = games.getHighestId(),
            composerCatalogChanges = composers.getHighestId(),
        )

        val random = RealRandomRepository(songs, composers, games, RecordingHatchet())
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L

        val FAVORITE = listOf(Favorite(1))
        val OFFLINE = listOf(Offline(1))

        val GAME = GameEntity(
            id = 1,
            name = "Game 1",
            hasVocalSongs = false,
            songCount = 0,
            sheetsPlayed = 0,
            isFavorite = false,
            isAvailableOffline = false,
        )
        val COMPOSER = ComposerEntity(
            id = 1,
            name = "Composer 1",
            songCount = 0,
            sheetsPlayed = 0,
            isFavorite = false,
            isAvailableOffline = false,
        )
        val SONG = SongEntity(
            id = 1,
            name = "Song 1",
            filename = "Game 1 - Song 1",
            pageCount = 1,
            altPageCount = 0,
            lyricPageCount = 0,
            gameName = "Game 1",
            game_id = 1,
            hasVocals = false,
            playCount = 0,
            isFavorite = false,
            isAvailableOffline = false,
            isAltSelected = false,
            lastModifiedOnServer = 0,
            lastDownloaded = 0,
        )
    }
}
