package com.vgleadsheets.repository.history

import com.vgleadsheets.conversion.mapListNotNullTo
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.database.source.ComposerPlayCountDataSource
import com.vgleadsheets.database.source.GamePlayCountDataSource
import com.vgleadsheets.database.source.SongHistoryDataSource
import com.vgleadsheets.database.source.SongPlayCountDataSource
import com.vgleadsheets.database.source.TagValuePlayCountDataSource
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.SongHistoryEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.logging.Hatchet

class RealSongHistoryRepository(
    private val songHistoryDataSource: SongHistoryDataSource,
    private val gamePlayCountDataSource: GamePlayCountDataSource,
    private val composerPlayCountDataSource: ComposerPlayCountDataSource,
    private val songPlayCountDataSource: SongPlayCountDataSource,
    private val tagValuePlayCountDataSource: TagValuePlayCountDataSource,
    private val gameDataSource: GameDataSource,
    private val composerDataSource: ComposerDataSource,
    private val tagValueDataSource: TagValueDataSource,
    private val songDataSource: SongDataSource,
    private val coroutineScope: CoroutineScope,
    private val dispatchers: SageDispatchers,
    private val hatchet: Hatchet,
) : SongHistoryRepository {
    override suspend fun clearUsage() {
        songHistoryDataSource.nukeTable()
        gamePlayCountDataSource.nukeTable()
        composerPlayCountDataSource.nukeTable()
        songPlayCountDataSource.nukeTable()
        tagValuePlayCountDataSource.nukeTable()
    }

    override fun recordSongPlay(
        song: Song,
        currentTime: Long,
    ) {
        coroutineScope.launch(dispatchers.disk) {
            hatchet.v("Recording play for song: ${song.gameName} - ${song.name}")

            songPlayCountDataSource.incrementPlayCount(song.id, currentTime)
            gamePlayCountDataSource.incrementPlayCount(song.gameId, currentTime)
            songHistoryDataSource.insert(
                SongHistoryEntry(
                    songId = song.id,
                    timeMs = currentTime
                )
            )

            incrementPlayCountForComposersForSong(song.id, currentTime)
            incrementPlayCountForTagValuesForSong(song.id, currentTime)
        }
    }

    override fun recordSongPlayLegacy(
        song: Song,
    ) {
        coroutineScope.launch(dispatchers.disk) {
            hatchet.v("Recording legacy play for song: ${song.gameName} - ${song.name}")

            songDataSource.incrementPlayCount(song.id)
            gameDataSource.incrementSheetsPlayed(song.gameId)
            incrementPlayCountForComposersForSongLegacy(song.id)
        }
    }

    override fun getSongPlayCount(songId: Long) = songPlayCountDataSource
        .getPlayCount(songId)

    override fun getMostPlaysGames() = gamePlayCountDataSource
        .getMostPlays()
        .mapListNotNullTo { item ->
            gameDataSource.getOneByIdOrNull(item.id)?.let { item to it }
        }

    override fun getMostPlaysComposers() = composerPlayCountDataSource
        .getMostPlays()
        .mapListNotNullTo { item ->
            composerDataSource.getOneByIdOrNull(item.id)?.let { item to it }
        }

    override fun getMostPlaysTagValues() = tagValuePlayCountDataSource
        .getMostPlays()
        .mapListNotNullTo { item ->
            tagValueDataSource.getOneByIdOrNull(item.id)?.let { item to it }
        }
        .map { list ->
            list.filter { pair -> !pair.second.isDifficultyValue() }
        }

    override fun getMostPlaysSongs() = songPlayCountDataSource
        .getMostPlays()
        .mapListNotNullTo { item ->
            songDataSource.getOneByIdOrNull(item.id)?.let { item to it }
        }

    override fun getRecentSongs() = songHistoryDataSource
        .getRecentSongs()
        .map { list ->
            list.filter { it.id != null }
                .distinctBy { it.songId }
                .mapNotNull { item -> songDataSource.getOneByIdOrNull(item.songId)?.let { item to it } }
                .take(MAXIMUM_SONG_HISTORY)
        }

    private suspend fun incrementPlayCountForComposersForSong(id: Long, currentTime: Long) {
        val composers = composerDataSource.getComposersForSongSync(id)

        composers.forEach {
            composerPlayCountDataSource.incrementPlayCount(it.id, currentTime)
        }
    }

    private suspend fun incrementPlayCountForComposersForSongLegacy(id: Long) {
        val composers = composerDataSource.getComposersForSongSync(id)

        composers.forEach {
            composerDataSource.incrementSheetsPlayed(it.id)
        }
    }

    private suspend fun incrementPlayCountForTagValuesForSong(id: Long, currentTime: Long) {
        val tagValues = tagValueDataSource.getTagValuesForSongSync(id)

        tagValues.forEach {
            tagValuePlayCountDataSource.incrementPlayCount(it.id, currentTime)
        }
    }

    companion object {
        const val MAXIMUM_SONG_HISTORY = 5
    }
}
