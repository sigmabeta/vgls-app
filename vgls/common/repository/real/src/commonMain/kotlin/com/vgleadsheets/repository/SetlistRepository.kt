package com.vgleadsheets.repository

import com.vgleadsheets.database.source.SetlistDataSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.sigmabeta.sage.time.TimeProvider

class SetlistRepository(
    private val setlistDataSource: SetlistDataSource,
    private val timeProvider: TimeProvider,
) {
    private val creating = Mutex()

    /** Every Setlist, most recently updated first. */
    fun getAll() = setlistDataSource.getAll()

    /** The Setlist with [id], or null once there is none. */
    fun getSetlist(id: Long) = setlistDataSource.getSetlist(id)

    /**
     * Saves a new, empty Setlist named by [defaultName] with the smallest positive number no
     * existing Setlist's name already uses, and returns its id.
     */
    suspend fun createSetlist(defaultName: (Int) -> String): Long = creating.withLock {
        val name = uniqueDefaultName(setlistDataSource.getAllNames().toSet(), defaultName)
        setlistDataSource.addSetlist(name, timeProvider.now().toEpochMilliseconds())
    }
}

/** [defaultName] for the smallest positive number whose name is not in [existingNames]. */
fun uniqueDefaultName(existingNames: Set<String>, defaultName: (Int) -> String): String =
    generateSequence(1) { it + 1 }
        .map(defaultName)
        .first { it !in existingNames }
