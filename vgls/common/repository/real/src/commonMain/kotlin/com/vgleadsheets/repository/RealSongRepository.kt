package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.SongAliasDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.AlternateSettingDataSource

class RealSongRepository(
    private val songDataSource: SongDataSource,
    private val songAliasDataSource: SongAliasDataSource,
    private val alternateSettingDataSource: AlternateSettingDataSource,
) : SongRepository {
    override fun getAllSongs() = songDataSource
        .getAll()

    override suspend fun getSongsPage(limit: Int, offset: Int) = songDataSource
        .getPage(limit, offset)

    override fun getFavoriteSongs() = songDataSource.getFavorites()

    override fun getSongsForGame(gameId: Long) = songDataSource
        .getSongsForGame(gameId)

    override suspend fun getSongsForGameSync(gameId: Long) = songDataSource
        .getSongsForGameSync(gameId)

    override fun getSongsForComposer(composerId: Long) = songDataSource
        .getSongsForComposer(composerId)

    override fun getSongsForTagValue(tagValueId: Long) = songDataSource
        .getSongsForTagValue(tagValueId)

    override fun getSong(songId: Long) = songDataSource.getOneById(songId)

    override suspend fun toggleAlternate(songId: Long) {
        val areFavoritesMigratedYet = false

        alternateSettingDataSource.toggleAlternate(songId)
    }

    override fun getAliasesForSong(songId: Long) = songAliasDataSource
        .getAliasesForSong(songId)

    override fun isAlternateSelected(id: Long) = alternateSettingDataSource.isAlternateSelected(id)
}
