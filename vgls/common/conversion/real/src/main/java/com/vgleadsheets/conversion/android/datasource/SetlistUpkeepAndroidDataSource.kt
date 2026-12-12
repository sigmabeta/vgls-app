package com.vgleadsheets.conversion.android.datasource

import com.vgleadsheets.database.android.dao.SetlistUpkeepRoomDao
import com.vgleadsheets.database.android.enitity.SetlistUpkeepEntity
import com.vgleadsheets.database.source.SetlistUpkeepDataSource
import com.vgleadsheets.model.setlist.SetlistUpkeep
import kotlinx.coroutines.flow.map

class SetlistUpkeepAndroidDataSource(
    private val roomImpl: SetlistUpkeepRoomDao,
) : SetlistUpkeepDataSource {
    override fun getKept() = roomImpl
        .getKept()
        .map { rows ->
            rows.groupBy { it.setlistId }.map { (setlistId, entries) ->
                SetlistUpkeep(
                    setlistId = setlistId,
                    paused = entries.first().paused,
                    songIds = entries.mapNotNull { it.songId },
                )
            }
        }

    override suspend fun keep(setlistId: Long, timeMs: Long) = roomImpl.insert(
        SetlistUpkeepEntity(setlistId = setlistId, paused = false, requestedAt = timeMs)
    )

    override suspend fun setPaused(setlistId: Long, paused: Boolean) = roomImpl.setPaused(setlistId, paused)

    override suspend fun release(setlistId: Long) = roomImpl.delete(setlistId)
}
