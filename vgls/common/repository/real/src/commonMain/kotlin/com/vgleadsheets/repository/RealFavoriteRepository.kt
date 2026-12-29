package com.vgleadsheets.repository

import com.vgleadsheets.conversion.mapListNotNullTo
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.FavoriteComposerDataSource
import com.vgleadsheets.database.source.FavoriteGameDataSource
import com.vgleadsheets.database.source.FavoriteSongDataSource

class RealFavoriteRepository(
    private val songDataSource: SongDataSource,
    private val gameDataSource: GameDataSource,
    private val composerDataSource: ComposerDataSource,
    private val favoriteSongDataSource: FavoriteSongDataSource,
    private val favoriteGameDataSource: FavoriteGameDataSource,
    private val favoriteComposerDataSource: FavoriteComposerDataSource,
) : FavoriteRepository {
    override suspend fun addFavoriteSong(id: Long) {
        favoriteSongDataSource.addFavorite(id)
    }

    override suspend fun addFavoriteGame(id: Long) {
        favoriteGameDataSource.addFavorite(id)
    }

    override suspend fun addFavoriteComposer(id: Long) {
        favoriteComposerDataSource.addFavorite(id)
    }

    override suspend fun removeFavoriteSong(id: Long) {
        favoriteSongDataSource.removeFavorite(id)
    }

    override suspend fun removeFavoriteGame(id: Long) {
        favoriteGameDataSource.removeFavorite(id)
    }

    override suspend fun removeFavoriteComposer(id: Long) {
        favoriteComposerDataSource.removeFavorite(id)
    }

    override fun getAllSongs() = favoriteSongDataSource
        .getAll()
        .mapListNotNullTo {
            songDataSource.getOneByIdOrNull(it.id)
        }

    override fun getAllGames() = favoriteGameDataSource
        .getAll()
        .mapListNotNullTo {
            gameDataSource.getOneByIdOrNull(it.id)
        }

    override fun getAllComposers() = favoriteComposerDataSource
        .getAll()
        .mapListNotNullTo {
            composerDataSource.getOneByIdOrNull(it.id)
        }

    override fun isFavoriteSong(id: Long) = favoriteSongDataSource.isFavoriteSong(id)

    override fun isFavoriteComposer(id: Long) = favoriteComposerDataSource.isFavoriteComposer(id)

    override fun isFavoriteGame(id: Long) = favoriteGameDataSource.isFavoriteGame(id)
}
