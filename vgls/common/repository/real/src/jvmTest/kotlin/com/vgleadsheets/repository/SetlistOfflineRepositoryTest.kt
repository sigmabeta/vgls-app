package com.vgleadsheets.repository

import com.vgleadsheets.database.source.SetlistUpkeepDataSource
import com.vgleadsheets.model.setlist.SetlistUpkeep
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.time.TimeProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/** When the kept Setlists' Songs are resolved again against the catalog. */
class SetlistOfflineRepositoryTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aCatalogWriteThatLeavesItsHighestIdAloneResolvesNothingAgain() = runTest(UnconfinedTestDispatcher()) {
        val highestId = MutableSharedFlow<Long>()
        var lookups = 0
        val repository = RealSetlistOfflineRepository(
            upkeepDataSource = OneKeptSetlist,
            songLookup = SongLookup {
                lookups++
                null
            },
            timeProvider = FixedTime,
            catalogChanges = highestId,
        )
        val following = repository.getKept().launchIn(backgroundScope)
        highestId.emit(HIGHEST_ID)
        val afterFirstId = lookups

        highestId.emit(HIGHEST_ID)
        highestId.emit(HIGHEST_ID)

        assertEquals(afterFirstId, lookups)
        following.cancel()
    }

    private object OneKeptSetlist : SetlistUpkeepDataSource {
        override fun getKept() = MutableStateFlow(listOf(SetlistUpkeep(1L, paused = false, songIds = listOf(SONG_ID))))

        override suspend fun keep(setlistId: Long, timeMs: Long) = Unit

        override suspend fun setPaused(setlistId: Long, paused: Boolean) = Unit

        override suspend fun release(setlistId: Long) = Unit
    }

    private object FixedTime : TimeProvider {
        override fun now() = Instant.fromEpochMilliseconds(0)

        override fun localDateFromString(date: String) = null

        override fun longDateTextFromMillis(timestamp: Long) = null

        override fun longDateTimeText(instant: Instant) = ""
    }

    private companion object {
        const val SONG_ID = 3L
        const val HIGHEST_ID = 40L
    }
}
