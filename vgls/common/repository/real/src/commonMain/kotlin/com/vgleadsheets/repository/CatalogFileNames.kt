package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.SongDataSource
import kotlinx.coroutines.flow.first

/** The file names the catalog stores Songs' Sheets under, as the Sheet retention reads them. */
interface CatalogFileNames {
    /** Every Song's file name. */
    suspend fun all(): Set<String>

    /** The Songs whose Sheets the catalog stores under [fileName], in one query. */
    suspend fun songsUsing(fileName: String): Set<Long>
}

/** [CatalogFileNames] from the catalog's Songs. */
class SongFileNames(private val songs: SongDataSource) : CatalogFileNames {
    override suspend fun all(): Set<String> = songs.getAll().first().mapTo(HashSet()) { it.filename }

    override suspend fun songsUsing(fileName: String): Set<Long> = songs.getIdsByFilename(fileName).toSet()
}
