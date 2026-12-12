package com.vgleadsheets.database.android.enitity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import com.vgleadsheets.database.android.enitity.SetlistUpkeepEntity.Companion.TABLE

/**
 * A Setlist the musician asked to keep available offline: the row is the request. Deleting it stops
 * keeping the Setlist offline (its downloaded Sheets stay), and deleting the Setlist deletes it.
 * [paused] is set by Cancel and cleared by Resume. [requestedAt] is epoch millis.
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
)
data class SetlistUpkeepEntity(
    @PrimaryKey val setlistId: Long,
    val paused: Boolean,
    val requestedAt: Long,
) {
    companion object {
        const val TABLE = "setlist_upkeep"
    }
}
