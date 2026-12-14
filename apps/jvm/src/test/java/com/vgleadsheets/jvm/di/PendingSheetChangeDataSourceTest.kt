package com.vgleadsheets.jvm.di

import com.vgleadsheets.conversion.android.datasource.PendingSheetChangeAndroidDataSource
import com.vgleadsheets.database.android.dao.PendingSheetChangeRoomDao
import com.vgleadsheets.database.android.enitity.PendingSheetChangeEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PendingSheetChangeDataSourceTest {
    @Test
    fun removingPendingChangesChunksIdsUnderSqlitesOldestParameterLimit() = runBlocking {
        val removed = mutableListOf<List<Long>>()
        val dao = object : PendingSheetChangeRoomDao {
            override suspend fun getAll(): List<PendingSheetChangeEntity> = emptyList()

            override suspend fun insert(entities: List<PendingSheetChangeEntity>) = Unit

            override suspend fun remove(ids: List<Long>) {
                removed += ids
            }
        }
        val ids = (1L..1200L).toList()

        PendingSheetChangeAndroidDataSource(dao).remove(ids)

        assertEquals(listOf(500, 500, 200), removed.map { it.size })
        assertEquals(ids, removed.flatten())
    }
}
