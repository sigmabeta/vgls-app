package com.vgleadsheets.repository

import com.vgleadsheets.model.alias.ComposerAlias
import com.vgleadsheets.model.alias.GameAlias
import com.vgleadsheets.model.alias.SongAlias
import com.vgleadsheets.model.history.Favorite
import com.vgleadsheets.model.history.Offline
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Lists built from stored ids, when the catalog no longer has row 2: the rest of the list still loads.
 * The stubs fail on any call they don't expect, so these also show that no stored row is deleted.
 */
class MissingCatalogRowsTest {
    @Test
    fun favoriteSongsSkipOneTheCatalogLost() = runTest {
        assertEquals(listOf(1L, 3L), favorites().getAllSongs().first().map { it.id })
    }

    @Test
    fun favoriteGamesSkipOneTheCatalogLost() = runTest {
        assertEquals(listOf(1L, 3L), favorites().getAllGames().first().map { it.id })
    }

    @Test
    fun favoriteComposersSkipOneTheCatalogLost() = runTest {
        assertEquals(listOf(1L, 3L), favorites().getAllComposers().first().map { it.id })
    }

    @Test
    fun offlineSongsSkipOneTheCatalogLost() = runTest {
        assertEquals(listOf(1L, 3L), offline().getAllSongs().first().map { it.id })
    }

    @Test
    fun offlineGamesSkipOneTheCatalogLost() = runTest {
        assertEquals(listOf(1L, 3L), offline().getAllGames().first().map { it.id })
    }

    @Test
    fun offlineComposersSkipOneTheCatalogLost() = runTest {
        assertEquals(listOf(1L, 3L), offline().getAllComposers().first().map { it.id })
    }

    @Test
    fun songSearchSkipsAnAliasOfASongTheCatalogLost() = runTest {
        assertEquals(
            listOf("Song 1 (Alias)", "Song 3 (Alias)"),
            search().searchSongsCombined("alias").first().map { it.name },
        )
    }

    @Test
    fun gameSearchSkipsAnAliasOfAGameTheCatalogLost() = runTest {
        assertEquals(
            listOf("Game 1 (Alias)", "Game 3 (Alias)"),
            search().searchGamesCombined("alias").first().map { it.name },
        )
    }

    @Test
    fun composerSearchSkipsAnAliasOfAComposerTheCatalogLost() = runTest {
        assertEquals(
            listOf("Composer 1 (Alias)", "Composer 3 (Alias)"),
            search().searchComposersCombined("alias").first().map { it.name },
        )
    }

    private fun favorites() = RealFavoriteRepository(
        songDataSource = catalogOf(songs(1, 3)),
        gameDataSource = catalogOf(games(1, 3)),
        composerDataSource = catalogOf(composers(1, 3)),
        favoriteSongDataSource = stub("getAll" to { flowOf(STORED_IDS.map(::Favorite)) }),
        favoriteGameDataSource = stub("getAll" to { flowOf(STORED_IDS.map(::Favorite)) }),
        favoriteComposerDataSource = stub("getAll" to { flowOf(STORED_IDS.map(::Favorite)) }),
        songCatalogChanges = flowOf(0L),
        gameCatalogChanges = flowOf(0L),
        composerCatalogChanges = flowOf(0L),
    )

    private fun offline() = RealOfflineRepository(
        songDataSource = catalogOf(songs(1, 3)),
        composerDataSource = catalogOf(composers(1, 3)),
        gameDataSource = catalogOf(games(1, 3)),
        offlineSongDataSource = stub("getAll" to { flowOf(STORED_IDS.map(::Offline)) }),
        offlineComposerDataSource = stub("getAll" to { flowOf(STORED_IDS.map(::Offline)) }),
        offlineGameDataSource = stub("getAll" to { flowOf(STORED_IDS.map(::Offline)) }),
        offlineUpdateResultDataSource = stub(),
        dbStatisticsDataSource = stub(),
        threeTenTime = stub(),
        songCatalogChanges = flowOf(0L),
        composerCatalogChanges = flowOf(0L),
        gameCatalogChanges = flowOf(0L),
    )

    private fun search() = RealSearchRepository(
        searchHistoryDataSource = stub(),
        songDataSource = catalogOf(songs(1, 3), FINDS_NOTHING),
        songAliasDataSource = stub(
            "searchByName" to { flowOf(STORED_IDS.map { SongAlias(null, it, "Alias", null) }) },
        ),
        gameDataSource = catalogOf(games(1, 3), FINDS_NOTHING),
        gameAliasDataSource = stub(
            "searchByName" to { flowOf(STORED_IDS.map { GameAlias(null, it, "Alias", null) }) },
        ),
        composerDataSource = catalogOf(composers(1, 3), FINDS_NOTHING),
        composerAliasDataSource = stub(
            "searchByName" to { flowOf(STORED_IDS.map { ComposerAlias(null, it, "Alias", null) }) },
        ),
    )

    private companion object {
        val STORED_IDS = listOf(1L, 2L, 3L)
        val FINDS_NOTHING: Pair<String, (Array<Any?>) -> Any?> = "searchByName" to { flowOf(emptyList<Any>()) }
    }
}
