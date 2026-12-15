package com.vgleadsheets.jvm.di

import com.vgleadsheets.conversion.android.converter.SetlistConverter
import com.vgleadsheets.conversion.android.datasource.SetlistAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.RetainedSheetAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.SetlistUpkeepAndroidDataSource
import com.vgleadsheets.database.android.UserContentDatabase
import com.vgleadsheets.repository.RealSetlistRepository
import com.vgleadsheets.repository.RealSetlistOfflineRepository
import com.vgleadsheets.repository.SongLookup
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import net.sigmabeta.sage.time.TimeProvider
import java.io.Closeable
import java.io.File
import kotlin.time.Instant

/**
 * One app session's view of the user-content database file: the database the desktop app builds,
 * with the repositories over it wired as the app wires them. Closing it ends the session, so opening
 * the same file again stands in for a restart.
 *
 * It holds no catalog, so every entry's Song resolves to null, as a vanished Song would.
 */
class UserContentStore private constructor(
    val database: UserContentDatabase,
    clock: TimeProvider,
) : Closeable {
    val setlists = RealSetlistRepository(
        SetlistAndroidDataSource(database.setlistDao(), SetlistConverter()),
        SongLookup { null },
        clock,
        flowOf(0L),
    )

    val setlistUpkeep = SetlistUpkeepAndroidDataSource(database.setlistUpkeepDao())

    val setlistOffline = RealSetlistOfflineRepository(
        setlistUpkeep,
        SongLookup { null },
        clock,
    )

    val retainedSheets = RetainedSheetAndroidDataSource(database.retainedSheetDao())

    override fun close() = database.close()

    companion object {
        fun open(file: File, clock: TimeProvider = StepClock()) = UserContentStore(
            JvmUserContentDatabase.build(file),
            clock,
        )
    }
}

/** A clock that moves on a millisecond every time it is read, so each write is strictly newer. */
class StepClock(private var millis: Long = START_MILLIS) : TimeProvider {
    override fun now(): Instant = Instant.fromEpochMilliseconds(millis++)

    override fun localDateFromString(date: String): LocalDate? = null

    override fun longDateTextFromMillis(timestamp: Long): String? = null

    override fun longDateTimeText(instant: Instant): String = instant.toString()

    private companion object {
        const val START_MILLIS = 1_700_000_000_000L
    }
}
