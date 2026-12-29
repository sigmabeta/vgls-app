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
import com.vgleadsheets.model.history.SongPlayCount
import com.vgleadsheets.model.history.TagValuePlayCount
import com.vgleadsheets.model.tag.TagValue
import com.vgleadsheets.repository.onCatalogChange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.logging.Hatchet

/**
 * Room-backed [SongHistoryRepository].
 *
 * The most-played and recent lists re-resolve their stored ids when their catalog table changes, so a
 * list opened while the catalog is missing rows picks them up after a refresh without reopening. A
 * catalog write that leaves the resolved list alone does not re-emit it.
 */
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
    private val songCatalogChanges: Flow<Long> = flowOf(0L),
    private val gameCatalogChanges: Flow<Long> = flowOf(0L),
    private val composerCatalogChanges: Flow<Long> = flowOf(0L),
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
        .onCatalogChange(gameCatalogChanges)
        .mapListNotNullTo { item ->
            gameDataSource.getOneByIdOrNull(item.id)?.let { item to it }
        }
        .distinctUntilChanged()

    override fun getMostPlaysComposers() = composerPlayCountDataSource
        .getMostPlays()
        .onCatalogChange(composerCatalogChanges)
        .mapListNotNullTo { item ->
            composerDataSource.getOneByIdOrNull(item.id)?.let { item to it }
        }
        .distinctUntilChanged()

    /**
     * Derived from the Songs' counts on every play and catalog update, never stored by Tag Value: a
     * catalog update numbers the Tag Values afresh, while a Song keeps its id.
     */
    override fun getMostPlaysTagValues() = combine(
        songPlayCountDataSource.getAll(),
        tagValueDataSource.getAll(),
    ) { songPlays, tagValues ->
        countTagValuePlays(songPlays, tagValues.filterNot { it.isDifficultyValue() })
            .sortedWith(MOST_PLAYS_FIRST)
    }

    override fun getMostPlaysSongs() = songPlayCountDataSource
        .getMostPlays()
        .onCatalogChange(songCatalogChanges)
        .mapListNotNullTo { item ->
            songDataSource.getOneByIdOrNull(item.id)?.let { item to it }
        }
        .distinctUntilChanged()

    override fun getRecentSongs() = songHistoryDataSource
        .getRecentSongs()
        .onCatalogChange(songCatalogChanges)
        .map { list ->
            list.filter { it.id != null }
                .distinctBy { it.songId }
                .mapNotNull { item -> songDataSource.getOneByIdOrNull(item.songId)?.let { item to it } }
                .take(MAXIMUM_SONG_HISTORY)
        }
        .distinctUntilChanged()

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

    private suspend fun countTagValuePlays(
        songPlays: List<SongPlayCount>,
        tagValues: List<TagValue>,
    ): List<Pair<TagValuePlayCount, TagValue>> {
        val playsBySong = songPlays.associateBy { it.id }
        val playsByTagValue = tagValueDataSource
            .getRelationsForSongs(songPlays.map { it.id })
            .groupBy({ it.tagValueId }, { playsBySong.getValue(it.songId) })

        // The list and the relations can come from either side of a catalog update. Every update numbers
        // the Tag Values from 1 again, so such a relation usually matches a different Tag Value, and the
        // counts are wrong until the update makes the Tag Values emit again. One with no match is skipped.
        return tagValues.mapNotNull { tagValue ->
            playsByTagValue[tagValue.id]?.let { plays ->
                val count = TagValuePlayCount(
                    id = tagValue.id,
                    playCount = plays.sumOf { it.playCount },
                    mostRecentPlay = plays.maxOf { it.mostRecentPlay },
                )
                count to tagValue
            }
        }
    }

    companion object {
        const val MAXIMUM_SONG_HISTORY = 5

        // The id comes last: it only settles two Tag Values that read the same.
        private val MOST_PLAYS_FIRST = compareByDescending<Pair<TagValuePlayCount, TagValue>> { it.first.playCount }
            .thenBy { it.second.name }
            .thenBy { it.second.tagKeyName }
            .thenBy { it.second.id }
    }
}
