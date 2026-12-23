package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.offline.SetlistOfflineKeeper
import com.vgleadsheets.offline.SetlistOfflineStatus
import com.vgleadsheets.repository.SetlistRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeTelemetry

/** Each recorded action as its wire name and detail; fails on anything else. */
internal fun FakeTelemetry.actions(): List<String> = calls.map { call ->
    val recorded = call as FakeTelemetry.Call.Action
    listOfNotNull(recorded.action.wireName, recorded.detail?.wireValue).joinToString(" ")
}

internal fun testDispatchers(dispatcher: CoroutineDispatcher) =
    SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)

internal fun neverDelay() = object : DelayManager {
    override fun shouldDelay() = false
}

internal fun TestScope.showDebugProvider(dispatchers: SageDispatchers) = ShowDebugProvider(
    DebugSettingsManager(FakeStorage()),
    backgroundScope,
    dispatchers,
)

internal class RecordingEventDispatcher : EventDispatcher {
    val events: MutableList<SageEvent> = mutableListOf()
    override val sendEvent: (SageEvent) -> Unit = { events += it }
    override fun addEventSink(sink: EventSink) = Unit
    override fun removeEventSink(sink: EventSink) = Unit
}

internal class FakeSetlistOfflineKeeper : SetlistOfflineKeeper {
    val calls: MutableList<String> = mutableListOf()
    private val statusFlow = MutableStateFlow<SetlistOfflineStatus>(SetlistOfflineStatus.NotKept)

    override fun status(setlistId: Long): Flow<SetlistOfflineStatus> = statusFlow

    override suspend fun keep(setlistId: Long) {
        calls += "keep:$setlistId"
    }

    override suspend fun cancel(setlistId: Long) {
        calls += "cancel:$setlistId"
    }

    override suspend fun resume(setlistId: Long) {
        calls += "resume:$setlistId"
    }

    override suspend fun stopKeeping(setlistId: Long) {
        calls += "stopKeeping:$setlistId"
    }
}

internal class FakeSetlistRepository(
    initialSetlists: List<Setlist> = emptyList(),
    initialEntries: Map<Long, List<SetlistEntry>> = emptyMap(),
) : SetlistRepository {
    private val setlistFlow = MutableStateFlow(initialSetlists)
    private val entriesBySetlist = initialEntries.mapValues { (_, entries) -> MutableStateFlow(entries) }
    private var nextId = (initialSetlists.maxOfOrNull { it.id } ?: 0L) + 1

    val createdIds: MutableList<Long> = mutableListOf()
    val createdWithSong: MutableList<Pair<Long, Long>> = mutableListOf()
    val addedEntries: MutableList<Pair<Long, Long>> = mutableListOf()
    val reordered: MutableList<Pair<Long, List<Long>>> = mutableListOf()
    val removed: MutableList<Pair<Long, Long>> = mutableListOf()

    override fun getAll(): Flow<List<Setlist>> = setlistFlow

    override fun getSetlist(id: Long): Flow<Setlist?> = setlistFlow.map { setlists ->
        setlists.firstOrNull { it.id == id }
    }

    override fun getEntries(setlistId: Long): Flow<List<SetlistEntry>> =
        entriesBySetlist[setlistId] ?: flowOf(emptyList())

    override suspend fun createSetlist(defaultName: (Int) -> String): Long {
        val id = nextId++
        createdIds += id
        setlistFlow.value = setlistFlow.value + Setlist(id, defaultName(1), 0L, 0L)
        return id
    }

    override suspend fun createSetlistWithSong(songId: Long, defaultName: (Int) -> String): Setlist {
        val id = nextId++
        createdWithSong += id to songId
        val setlist = Setlist(id, defaultName(1), 0L, 0L)
        setlistFlow.value = setlistFlow.value + setlist
        return setlist
    }

    override suspend fun addEntry(setlistId: Long, songId: Long) {
        addedEntries += setlistId to songId
    }

    override suspend fun rename(id: Long, name: String) = Unit

    override suspend fun reorderEntries(setlistId: Long, entryIdsInOrder: List<Long>) {
        reordered += setlistId to entryIdsInOrder
    }

    override suspend fun removeEntry(setlistId: Long, entryId: Long) {
        removed += setlistId to entryId
    }

    override suspend fun delete(id: Long) = Unit
}

internal fun testSong(id: Long) = Song(
    id = id,
    name = "Song $id",
    filename = "Game - Song $id",
    gameId = 2L,
    gameName = "Game",
    game = null,
    hasVocals = false,
    pageCount = 2,
    altPageCount = 0,
    lyricPageCount = 0,
    composers = null,
    playCount = 0,
    isFavorite = false,
    isAvailableOffline = false,
    isAltSelected = false,
    lastModifiedOnServer = 0L,
    lastDownloaded = 0L,
)
