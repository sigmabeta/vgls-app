package com.vgleadsheets.conversion.android.datasource

import com.vgleadsheets.conversion.android.converter.SetlistConverter
import com.vgleadsheets.conversion.mapListTo
import com.vgleadsheets.database.android.dao.SetlistRoomDao
import com.vgleadsheets.database.android.enitity.SetlistEntity
import com.vgleadsheets.database.source.SetlistDataSource
import kotlinx.coroutines.flow.map

class SetlistAndroidDataSource(
    private val roomImpl: SetlistRoomDao,
    private val converter: SetlistConverter,
) : SetlistDataSource {
    override fun getAll() = roomImpl
        .getAll()
        .mapListTo { converter.entityToModel(it) }

    override fun getSetlist(id: Long) = roomImpl
        .getSetlist(id)
        .map { entity -> entity?.let { converter.entityToModel(it) } }

    override suspend fun getAllNames() = roomImpl.getAllNames()

    override suspend fun addSetlist(name: String, timeMs: Long) = roomImpl.insert(
        SetlistEntity(name = name, createdAt = timeMs, updatedAt = timeMs)
    )
}
