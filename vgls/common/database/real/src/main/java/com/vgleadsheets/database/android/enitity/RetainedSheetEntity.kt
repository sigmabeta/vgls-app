package com.vgleadsheets.database.android.enitity

import androidx.room.Entity
import com.vgleadsheets.database.android.enitity.RetainedSheetEntity.Companion.TABLE

/**
 * The last verified copy of a kept Song's Sheet for one part: see `RetainedSheet`. [songId] is the
 * catalog Song id; the catalog lives in another database, so there is no foreign key to it.
 */
@Entity(
    tableName = TABLE,
    primaryKeys = ["songId", "partApiId", "isAlternate"],
)
data class RetainedSheetEntity(
    val songId: Long,
    val partApiId: String,
    val isAlternate: Boolean,
    val fileName: String,
    val verifiedAt: Long,
    val outdated: Boolean,
) {
    companion object {
        const val TABLE = "retained_sheet"
    }
}
