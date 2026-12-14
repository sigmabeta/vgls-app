package com.vgleadsheets.database.android.enitity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.vgleadsheets.database.android.enitity.PendingSheetChangeEntity.Companion.TABLE

/**
 * A catalog refresh change waiting for Sheet retention, committed with the catalog write so it
 * survives cancellation or process death before the retention hears about it.
 */
@Entity(tableName = TABLE)
data class PendingSheetChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val committedAt: Long,
    val songId: Long,
    val beforeFileName: String,
    val beforeHasVocals: Boolean,
    val beforeAltPageCount: Int,
    val afterFileName: String,
    val afterHasVocals: Boolean,
    val afterAltPageCount: Int,
) {
    companion object {
        const val TABLE = "pending_sheet_change"
    }
}
