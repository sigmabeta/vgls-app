package com.vgleadsheets.database.source

/**
 * A catalog change recorded in the same transaction as the catalog write, waiting for Sheet
 * retention to apply it. [id] orders changes; rows are inserted with id 0. [committedAt] is when the
 * catalog commit happened (epoch millis), used to avoid outdating Sheets verified since.
 */
data class PendingSheetChange(
    val id: Long,
    val committedAt: Long,
    val songId: Long,
    val beforeFileName: String,
    val beforeHasVocals: Boolean,
    val beforeAltPageCount: Int,
    val afterFileName: String,
    val afterHasVocals: Boolean,
    val afterAltPageCount: Int,
)

/** The catalog changes waiting for Sheet retention bookkeeping, oldest first. */
interface PendingSheetChangeDataSource {
    /** Every pending row, in the order the refreshes recorded them. */
    suspend fun getAll(): List<PendingSheetChange>

    /** Records [changes] as pending, in order. */
    suspend fun insert(changes: List<PendingSheetChange>)

    /** Forgets the pending rows with [ids] once their bookkeeping has been applied. */
    suspend fun remove(ids: Collection<Long>)
}
