package com.vgleadsheets.repository

import com.vgleadsheets.conversion.mapListNotNullTo
import com.vgleadsheets.database.dao.ComposerAliasDataSource
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameAliasDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongAliasDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.SearchHistoryDataSource
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.SearchHistoryEntry
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class RealSearchRepository(
    private val searchHistoryDataSource: SearchHistoryDataSource,
    private val songDataSource: SongDataSource,
    private val songAliasDataSource: SongAliasDataSource,
    private val gameDataSource: GameDataSource,
    private val gameAliasDataSource: GameAliasDataSource,
    private val composerDataSource: ComposerDataSource,
    private val composerAliasDataSource: ComposerAliasDataSource,
) : SearchRepository {
    override fun getRecentSearches() = searchHistoryDataSource
        .getRecentEntries()

    override suspend fun addToSearchHistory(query: String) = searchHistoryDataSource.add(
        SearchHistoryEntry(
            null,
            query,
            System.currentTimeMillis()
        )
    )

    override suspend fun removeFromSearchHistory(id: Long) = searchHistoryDataSource.removeEntry(id)

    override fun searchSongsCombined(searchQuery: String) = combine(
        searchSongs(searchQuery),
        searchSongAliases(searchQuery)
    ) { songs: List<Song>, songAliases: List<Song> ->
        songs + songAliases
    }.map { songs ->
        songs.distinctBy { it.id }
    }

    override fun searchGamesCombined(searchQuery: String) = combine(
        searchGames(searchQuery),
        searchGameAliases(searchQuery)
    ) { games: List<Game>, gameAliases: List<Game> ->
        games + gameAliases
    }.map { games ->
        games.distinctBy { it.id }
    }

    override fun searchComposersCombined(searchQuery: String) = combine(
        searchComposers(searchQuery),
        searchComposerAliases(searchQuery)
    ) { composers: List<Composer>, composerAliases: List<Composer> ->
        composers + composerAliases
    }.map { composers ->
        composers.distinctBy { it.id }
    }

    @Suppress("MaxLineLength")
    private fun searchSongs(searchQuery: String) = songDataSource
        .searchByName("%$searchQuery%") // Percent characters allow characters before and after the query to match.

    @Suppress("MaxLineLength")
    private fun searchSongAliases(searchQuery: String) = songAliasDataSource
        .searchByName("%$searchQuery%") // Percent characters allow characters before and after the query to match.
        .mapListNotNullTo { alias ->
            songDataSource.getOneByIdOrNull(alias.songId)?.let { song ->
                song.copy(name = "${song.name} (${alias.name})")
            }
        }

    @Suppress("MaxLineLength")
    private fun searchGames(searchQuery: String) = gameDataSource
        .searchByName("%$searchQuery%") // Percent characters allow characters before and after the query to match.

    @Suppress("MaxLineLength")
    private fun searchGameAliases(searchQuery: String) = gameAliasDataSource
        .searchByName("%$searchQuery%") // Percent characters allow characters before and after the query to match.
        .mapListNotNullTo { alias ->
            gameDataSource.getOneByIdOrNull(alias.gameId)?.let { game ->
                game.copy(name = "${game.name} (${alias.name})")
            }
        }

    @Suppress("MaxLineLength")
    private fun searchComposers(searchQuery: String) = composerDataSource
        .searchByName("%$searchQuery%") // Percent characters allow characters before and after the query to match.

    @Suppress("MaxLineLength")
    private fun searchComposerAliases(searchQuery: String) = composerAliasDataSource
        .searchByName("%$searchQuery%") // Percent characters allow characters before and after the query to match.
        .mapListNotNullTo { alias ->
            composerDataSource.getOneByIdOrNull(alias.composerId)?.let { composer ->
                composer.copy(name = "${composer.name} (${alias.name})")
            }
        }
}
