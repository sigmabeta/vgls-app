package com.vgleadsheets.database.android.dao

import androidx.room.Dao
import androidx.room.Query
import com.vgleadsheets.database.android.dao.RoomDao.Companion.DELETE
import com.vgleadsheets.database.android.enitity.TagValuePlayCountEntity

@Dao
interface TagValuePlayCountRoomDao {
    @Query(QUERY_DELETE)
    suspend fun nukeTable()

    companion object {
        private const val QUERY_DELETE = "$DELETE ${TagValuePlayCountEntity.TABLE}"
    }
}
