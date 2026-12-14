package com.vgleadsheets.conversion.android.datasource

import com.vgleadsheets.database.android.dao.PendingSheetChangeRoomDao
import com.vgleadsheets.database.android.enitity.PendingSheetChangeEntity
import com.vgleadsheets.database.source.PendingSheetChange
import com.vgleadsheets.database.source.PendingSheetChangeDataSource

class PendingSheetChangeAndroidDataSource(
    private val roomImpl: PendingSheetChangeRoomDao,
) : PendingSheetChangeDataSource {
    override suspend fun getAll() = roomImpl.getAll().map { it.toModel() }

    override suspend fun insert(changes: List<PendingSheetChange>) = roomImpl.insert(
        changes.map { it.toEntity() }
    )

    override suspend fun remove(ids: Collection<Long>) = ids.chunked(CHUNK).forEach { roomImpl.remove(it) }

    private fun PendingSheetChangeEntity.toModel() = PendingSheetChange(
        id = id,
        committedAt = committedAt,
        songId = songId,
        beforeFileName = beforeFileName,
        beforeHasVocals = beforeHasVocals,
        beforeAltPageCount = beforeAltPageCount,
        afterFileName = afterFileName,
        afterHasVocals = afterHasVocals,
        afterAltPageCount = afterAltPageCount,
    )

    private fun PendingSheetChange.toEntity() = PendingSheetChangeEntity(
        committedAt = committedAt,
        songId = songId,
        beforeFileName = beforeFileName,
        beforeHasVocals = beforeHasVocals,
        beforeAltPageCount = beforeAltPageCount,
        afterFileName = afterFileName,
        afterHasVocals = afterHasVocals,
        afterAltPageCount = afterAltPageCount,
    )

    private companion object {
        /** Kept under SQLite's oldest bound-parameter limit (999). */
        const val CHUNK = 500
    }
}
