package com.vgleadsheets.database.dao

import kotlinx.coroutines.flow.Flow

interface DataSource<ModelType> {
    fun getOneById(id: Long): Flow<ModelType>

    suspend fun getOneByIdSync(id: Long): ModelType

    /**
     * The row with [id], or null when the table no longer has it. Unlike [getOneByIdSync], which fails
     * on a missing row, this is safe for a stored reference such as a favorite or a Setlist entry.
     */
    suspend fun getOneByIdOrNull(id: Long): ModelType?

    fun getAll(): Flow<List<ModelType>>

    suspend fun remove(ids: List<Long>)

    suspend fun insert(models: List<ModelType>)

    suspend fun nukeTable()
}
