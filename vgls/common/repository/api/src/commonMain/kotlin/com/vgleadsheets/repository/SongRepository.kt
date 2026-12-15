package com.vgleadsheets.repository

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.alias.SongAlias
import kotlinx.coroutines.flow.Flow

/** The catalog's Songs, the aliases they go by, and the musician's choice of alternate Sheet. */
interface SongRepository {
    fun getAllSongs(): Flow<List<Song>>

    /** At most [limit] Songs, skipping the first [offset], in the catalog's order. */
    suspend fun getSongsPage(limit: Int, offset: Int): List<Song>

    fun getFavoriteSongs(): Flow<List<Song>>

    fun getSongsForGame(gameId: Long): Flow<List<Song>>

    suspend fun getSongsForGameSync(gameId: Long): List<Song>

    fun getSongsForComposer(composerId: Long): Flow<List<Song>>

    fun getSongsForTagValue(tagValueId: Long): Flow<List<Song>>

    fun getSong(songId: Long): Flow<Song>

    /** Switches the Song with [songId] between its main and alternate Sheet. */
    suspend fun toggleAlternate(songId: Long)

    fun getAliasesForSong(songId: Long): Flow<List<SongAlias>>

    /** Whether the musician chose the alternate Sheet of the Song with [id]. */
    fun isAlternateSelected(id: Long): Flow<Boolean>
}
