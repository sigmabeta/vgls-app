package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.GameDataSource

class RealGameRepository(
    private val gameDataSource: GameDataSource,
) : GameRepository {
    override fun getAllGames() = gameDataSource
        .getAll()

    override suspend fun getGamesPage(limit: Int, offset: Int) = gameDataSource
        .getPage(limit, offset)

    override fun getFavoriteGames() = gameDataSource
        .getFavorites()

    override fun getGame(gameId: Long) = gameDataSource
        .getOneById(gameId)

    override suspend fun getGameSync(gameId: Long) = gameDataSource
        .getOneByIdSync(gameId)

    override fun getMostSongsGames() = gameDataSource
        .getMostSongsGames()
}
