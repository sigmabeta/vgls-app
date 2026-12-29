package com.vgleadsheets.repository.history

import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.ComposerPlayCount
import com.vgleadsheets.model.history.GamePlayCount
import com.vgleadsheets.model.history.SongHistoryEntry
import com.vgleadsheets.model.history.SongPlayCount
import com.vgleadsheets.model.history.TagValuePlayCount
import com.vgleadsheets.model.tag.TagValue
import kotlinx.coroutines.flow.Flow

/** The musician's play history and the play counts derived from it. */
interface SongHistoryRepository {
    /** Forgets every recorded play. */
    suspend fun clearUsage()

    /** Records a play of [song] at [currentTime] (epoch milliseconds), in the background. */
    fun recordSongPlay(song: Song, currentTime: Long)

    /** Records a play of [song] in the legacy per-item counters, in the background. */
    fun recordSongPlayLegacy(song: Song)

    fun getSongPlayCount(songId: Long): Flow<SongPlayCount?>

    fun getMostPlaysGames(): Flow<List<Pair<GamePlayCount, Game>>>

    fun getMostPlaysComposers(): Flow<List<Pair<ComposerPlayCount, Composer>>>

    /** Every played Tag Value by its Songs' plays added up, most played first, difficulty values excluded. */
    fun getMostPlaysTagValues(): Flow<List<Pair<TagValuePlayCount, TagValue>>>

    fun getMostPlaysSongs(): Flow<List<Pair<SongPlayCount, Song>>>

    /** The most recently played distinct Songs, newest first. */
    fun getRecentSongs(): Flow<List<Pair<SongHistoryEntry, Song>>>
}
