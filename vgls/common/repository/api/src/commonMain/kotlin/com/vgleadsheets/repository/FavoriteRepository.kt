package com.vgleadsheets.repository

import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import kotlinx.coroutines.flow.Flow

/** The Songs, Games and Composers the musician marked as favorites. */
interface FavoriteRepository {
    suspend fun addFavoriteSong(id: Long)

    suspend fun addFavoriteGame(id: Long)

    suspend fun addFavoriteComposer(id: Long)

    suspend fun removeFavoriteSong(id: Long)

    suspend fun removeFavoriteGame(id: Long)

    suspend fun removeFavoriteComposer(id: Long)

    fun getAllSongs(): Flow<List<Song>>

    fun getAllGames(): Flow<List<Game>>

    fun getAllComposers(): Flow<List<Composer>>

    fun isFavoriteSong(id: Long): Flow<Boolean>

    fun isFavoriteComposer(id: Long): Flow<Boolean>

    fun isFavoriteGame(id: Long): Flow<Boolean>
}
