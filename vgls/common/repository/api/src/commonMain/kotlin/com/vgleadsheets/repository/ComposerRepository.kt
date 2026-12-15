package com.vgleadsheets.repository

import com.vgleadsheets.model.Composer
import kotlinx.coroutines.flow.Flow

/** The catalog's Composers. */
interface ComposerRepository {
    fun getAllComposers(): Flow<List<Composer>>

    /** At most [limit] Composers, skipping the first [offset], in the catalog's order. */
    suspend fun getComposersPage(limit: Int, offset: Int): List<Composer>

    fun getFavoriteComposers(): Flow<List<Composer>>

    fun getComposersForSong(songId: Long): Flow<List<Composer>>

    /** The Composers of the Song whose id is [composerId] (despite its name, a Song id). */
    suspend fun getComposersForSongSync(composerId: Long): List<Composer>

    fun getComposer(composerId: Long): Flow<Composer>

    /** Composers ordered by how many Songs they have, most first. */
    fun getMostSongsComposers(): Flow<List<Composer>>
}
