package com.vgleadsheets.database.android.enitity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vgleadsheets.database.android.enitity.SetlistEntryEntity.Companion.TABLE

/**
 * One occurrence of a Song in a Setlist. [songId] is the catalog Song id; the catalog lives in
 * another database, so there is no foreign key to it and an entry outlives its Song's removal. The
 * same Song can appear many times in one Setlist, each entry with its own [position].
 */
@Entity(
    tableName = TABLE,
    foreignKeys = [
        ForeignKey(
            entity = SetlistEntity::class,
            parentColumns = ["id"],
            childColumns = ["setlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("setlistId")],
)
data class SetlistEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val setlistId: Long,
    val songId: Long,
    val position: Int,
) {
    companion object {
        const val TABLE = "setlist_entry"
    }
}
