package com.vgleadsheets.database.source

import com.vgleadsheets.model.RetainedSheet
import kotlinx.coroutines.flow.Flow

/** The last verified copy of each kept Sheet: one row per Song, part and alternate. */
interface RetainedSheetDataSource {
    /** Every row, re-emitted as they change. */
    fun getAll(): Flow<List<RetainedSheet>>

    /** Records [sheet] as its Song's part's last verified copy, replacing the one before. */
    suspend fun record(sheet: RetainedSheet)

    /** Marks every row of these Songs outdated: a newer version of their Sheets is wanted. */
    suspend fun markOutdated(songIds: Collection<Long>)

    /** Forgets these Songs' rows. Their files stay where they are. */
    suspend fun remove(songIds: Collection<Long>)
}
