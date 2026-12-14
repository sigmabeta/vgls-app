package com.vgleadsheets.database.source

import com.vgleadsheets.model.RetainedSheet
import kotlinx.coroutines.flow.Flow

/** The last verified copy of each kept Sheet: one row per Song, part and alternate. */
interface RetainedSheetDataSource {
    /** Every row, re-emitted as they change. */
    fun getAll(): Flow<List<RetainedSheet>>

    /** The row for this Song's part and alternate, or null when there is none. */
    suspend fun getOne(songId: Long, partApiId: String, isAlternate: Boolean): RetainedSheet?

    /** The Songs whose rows name this file: the Sheet stored under [fileName] for this part and alternate. */
    suspend fun songsNaming(fileName: String, partApiId: String, isAlternate: Boolean): Set<Long>

    /** Records [sheet] as its Song's part's last verified copy, replacing the one before. */
    suspend fun record(sheet: RetainedSheet)

    /**
     * Marks the rows of these Songs outdated: a newer version of their Sheets is wanted. When
     * [verifiedBefore] is given, rows verified at or after it are left as they are.
     */
    suspend fun markOutdated(songIds: Collection<Long>, verifiedBefore: Long? = null)

    /** Forgets the row for this Song's part and alternate. Its file stays where it is. */
    suspend fun removeOne(songId: Long, partApiId: String, isAlternate: Boolean)

    /** Forgets these Songs' rows. Their files stay where they are. */
    suspend fun remove(songIds: Collection<Long>)
}
