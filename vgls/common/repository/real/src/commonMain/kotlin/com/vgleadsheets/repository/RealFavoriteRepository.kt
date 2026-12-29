package com.vgleadsheets.repository

import com.vgleadsheets.conversion.mapListNotNullTo
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.FavoriteComposerDataSource
import com.vgleadsheets.database.source.FavoriteGameDataSource
import com.vgleadsheets.database.source.FavoriteSongDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

/**
 * Room-backed [FavoriteRepository].
 *
 * Each list re-resolves its stored ids when its catalog table changes, so a list opened while the
 * catalog is missing rows picks them up after a refresh without reopening. A catalog write that
 * leaves the resolved list alone does not re-emit it.
 */
class RealFavoriteRepository(
    private val songDataSource: SongDataSource,
    private val gameDataSource: GameDataSource,
    private val composerDataSource: ComposerDataSource,
    private val favoriteSongDataSource: FavoriteSongDataSource,
    private val favoriteGameDataSource: FavoriteGameDataSource,
    private val favoriteComposerDataSource: FavoriteComposerDataSource,
    private val songCatalogChanges: Flow<Long> = flowOf(0L),
    private val gameCatalogChanges: Flow<Long> = flowOf(0L),
    private val composerCatalogChanges: Flow<Long> = flowOf(0L),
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
        .onCatalogChange(songCatalogChanges)
        .mapListNotNullTo {
            songDataSource.getOneByIdOrNull(it.id)
        }
        .distinctUntilChanged()

    override fun getAllGames() = favoriteGameDataSource
        .getAll()
        .onCatalogChange(gameCatalogChanges)
        .mapListNotNullTo {
            gameDataSource.getOneByIdOrNull(it.id)
        }
        .distinctUntilChanged()

    override fun getAllComposers() = favoriteComposerDataSource
        .getAll()
        .onCatalogChange(composerCatalogChanges)
        .mapListNotNullTo {
            composerDataSource.getOneByIdOrNull(it.id)
        }
        .distinctUntilChanged()

    override fun isFavoriteSong(id: Long) = favoriteSongDataSource.isFavoriteSong(id)

    override fun isFavoriteComposer(id: Long) = favoriteComposerDataSource.isFavoriteComposer(id)

    override fun isFavoriteGame(id: Long) = favoriteGameDataSource.isFavoriteGame(id)
}
