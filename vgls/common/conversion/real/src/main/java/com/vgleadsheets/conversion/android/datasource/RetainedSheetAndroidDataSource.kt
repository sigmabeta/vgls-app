package com.vgleadsheets.conversion.android.datasource

import com.vgleadsheets.database.android.dao.RetainedSheetRoomDao
import com.vgleadsheets.database.android.enitity.RetainedSheetEntity
import com.vgleadsheets.database.source.RetainedSheetDataSource
import com.vgleadsheets.model.RetainedSheet
import kotlinx.coroutines.flow.map

class RetainedSheetAndroidDataSource(
    private val roomImpl: RetainedSheetRoomDao,
) : RetainedSheetDataSource {
    override fun getAll() = roomImpl.getAll().map { rows -> rows.map { it.toModel() } }

    override suspend fun getOne(songId: Long, partApiId: String, isAlternate: Boolean) =
        roomImpl.getOne(songId, partApiId, isAlternate)?.toModel()

    override suspend fun songsNaming(fileName: String, partApiId: String, isAlternate: Boolean) =
        roomImpl.songsNaming(fileName, partApiId, isAlternate).toSet()

    override suspend fun record(sheet: RetainedSheet) = roomImpl.upsert(
        RetainedSheetEntity(
            songId = sheet.songId,
            partApiId = sheet.partApiId,
            isAlternate = sheet.isAlternate,
            fileName = sheet.fileName,
            verifiedAt = sheet.verifiedAt,
            outdated = sheet.outdated,
        ),
    )

    override suspend fun markOutdated(songIds: Collection<Long>, verifiedBefore: Long?) =
        songIds.chunked(CHUNK).forEach {
            if (verifiedBefore == null) roomImpl.markOutdated(it) else roomImpl.markOutdatedBefore(it, verifiedBefore)
        }

    override suspend fun removeOne(songId: Long, partApiId: String, isAlternate: Boolean) =
        roomImpl.removeOne(songId, partApiId, isAlternate)

    override suspend fun remove(songIds: Collection<Long>) = songIds.chunked(CHUNK).forEach { roomImpl.remove(it) }

    private fun RetainedSheetEntity.toModel() =
        RetainedSheet(songId, partApiId, isAlternate, fileName, verifiedAt, outdated)

    private companion object {
        /** Kept under SQLite's oldest bound-parameter limit (999). */
        const val CHUNK = 500
    }
}
