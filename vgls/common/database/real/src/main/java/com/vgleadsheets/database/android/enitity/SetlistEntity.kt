package com.vgleadsheets.database.android.enitity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.vgleadsheets.database.android.enitity.SetlistEntity.Companion.TABLE

@Entity(
    tableName = TABLE
)
data class SetlistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
) {
    companion object {
        const val TABLE = "setlist"
    }
}
