package com.vgleadsheets.repository

import com.vgleadsheets.model.Game
import kotlinx.coroutines.flow.Flow

/** The catalog's Games. */
interface GameRepository {
    fun getAllGames(): Flow<List<Game>>

    /** At most [limit] Games, skipping the first [offset], in the catalog's order. */
    suspend fun getGamesPage(limit: Int, offset: Int): List<Game>

    fun getFavoriteGames(): Flow<List<Game>>

    fun getGame(gameId: Long): Flow<Game>

    suspend fun getGameSync(gameId: Long): Game

    /** Games ordered by how many Songs they have, most first. */
    fun getMostSongsGames(): Flow<List<Game>>
}
