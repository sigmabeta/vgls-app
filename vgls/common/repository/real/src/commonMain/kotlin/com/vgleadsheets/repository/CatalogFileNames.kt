package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.SongDataSource
import kotlinx.coroutines.flow.first

/** The file names the catalog stores Songs' Sheets under, as the Sheet retention reads them. */
interface CatalogFileNames {
    /** The file name of the Song with [songId], or null when the catalog no longer has it. */
    suspend fun of(songId: Long): String?

    /** Every Song's file name. */
    suspend fun all(): Set<String>
}

/** [CatalogFileNames] from the catalog's Songs. */
class SongFileNames(private val songs: SongDataSource) : CatalogFileNames {
    override suspend fun of(songId: Long): String? = songs.getOneByIdOrNull(songId)?.filename

    override suspend fun all(): Set<String> = songs.getAll().first().mapTo(HashSet()) { it.filename }
}
