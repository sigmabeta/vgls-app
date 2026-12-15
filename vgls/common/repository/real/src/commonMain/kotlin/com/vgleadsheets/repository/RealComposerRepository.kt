package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.model.Composer
import kotlinx.coroutines.flow.Flow

class RealComposerRepository(
    private val composerDataSource: ComposerDataSource,
) : ComposerRepository {
    override fun getAllComposers() = composerDataSource
        .getAll()

    override suspend fun getComposersPage(limit: Int, offset: Int) = composerDataSource
        .getPage(limit, offset)

    override fun getFavoriteComposers() = composerDataSource.getFavorites()

    override fun getComposersForSong(songId: Long) = composerDataSource
        .getComposersForSong(songId)

    override suspend fun getComposersForSongSync(composerId: Long) = composerDataSource
        .getComposersForSongSync(composerId)

    override fun getComposer(composerId: Long): Flow<Composer> = composerDataSource
        .getOneById(composerId)

    override fun getMostSongsComposers() = composerDataSource
        .getMostSongsComposers()
}
