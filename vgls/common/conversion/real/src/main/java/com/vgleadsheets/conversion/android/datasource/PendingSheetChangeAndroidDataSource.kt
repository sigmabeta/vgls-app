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

    override suspend fun remove(ids: Collection<Long>) = roomImpl.remove(ids.toList())

    private fun PendingSheetChangeEntity.toModel() = PendingSheetChange(
        id = id,
        songId = songId,
        beforeFileName = beforeFileName,
        beforeHasVocals = beforeHasVocals,
        beforeAltPageCount = beforeAltPageCount,
        afterFileName = afterFileName,
        afterHasVocals = afterHasVocals,
        afterAltPageCount = afterAltPageCount,
    )

    private fun PendingSheetChange.toEntity() = PendingSheetChangeEntity(
        songId = songId,
        beforeFileName = beforeFileName,
        beforeHasVocals = beforeHasVocals,
        beforeAltPageCount = beforeAltPageCount,
        afterFileName = afterFileName,
        afterHasVocals = afterHasVocals,
        afterAltPageCount = afterAltPageCount,
    )
}
