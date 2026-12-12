package com.vgleadsheets.conversion.android.datasource

import com.vgleadsheets.conversion.android.converter.SetlistConverter
import com.vgleadsheets.conversion.mapListTo
import com.vgleadsheets.database.android.dao.SetlistRoomDao
import com.vgleadsheets.database.android.enitity.SetlistEntity
import com.vgleadsheets.database.android.enitity.SetlistEntryEntity
import com.vgleadsheets.database.source.SetlistDataSource
import com.vgleadsheets.model.setlist.SetlistEntry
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

    override fun getEntries(setlistId: Long) = roomImpl
        .getEntries(setlistId)
        .map { entities -> entities.map { it.toModel() } }

    override suspend fun getAllNames() = roomImpl.getAllNames()

    override suspend fun addSetlist(name: String, timeMs: Long) = roomImpl.insert(
        SetlistEntity(name = name, createdAt = timeMs, updatedAt = timeMs)
    )

    override suspend fun addEntry(setlistId: Long, songId: Long, timeMs: Long) =
        roomImpl.appendEntry(setlistId, songId, timeMs)

    /** The Song is resolved above this layer, against the catalog; it starts unresolved. */
    private fun SetlistEntryEntity.toModel() = SetlistEntry(
        id = id,
        songId = songId,
        position = position,
    )
}
