package com.vgleadsheets.ui.viewer

import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongAliasDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.database.source.AlternateSettingDataSource
import com.vgleadsheets.database.source.ComposerPlayCountDataSource
import com.vgleadsheets.database.source.GamePlayCountDataSource
import com.vgleadsheets.database.source.SongHistoryDataSource
import com.vgleadsheets.database.source.SongPlayCountDataSource
import com.vgleadsheets.database.source.TagValuePlayCountDataSource
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.environment.Environment
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.repository.RealSongRepository
import com.vgleadsheets.repository.history.RealSongHistoryRepository
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.settings.part.SelectedPartManager
import com.vgleadsheets.testing.stub
import com.vgleadsheets.timers.TimerScale
import com.vgleadsheets.urlinfo.UrlInfoProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.environment.EnvironmentManager
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.telemetry.Telemetry
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeTelemetry
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.wakelocks.WakeLockManager

/**
 * A [ViewerViewModel] over in-memory stand-ins, run on [dispatcher]. [songs] are the catalog's Songs by
 * id and [setlistEntries] every Setlist's entries; anything else the data layer is asked for is empty.
 * The events the view-model sends land in [events].
 */
internal fun TestScope.viewerViewModel(
    dispatcher: TestDispatcher,
    args: ViewerArgs,
    timerScale: TimerScale = TimerScale.Identity,
    telemetry: Telemetry = FakeTelemetry(),
    songs: List<Song> = emptyList(),
    setlistEntries: List<SetlistEntry> = emptyList(),
    events: MutableList<SageEvent> = mutableListOf(),
    sinks: MutableList<EventSink> = mutableListOf(),
    wakeLockManager: WakeLockManager = NoWakeLockManager,
    storage: Storage = FakeStorage(),
): ViewerViewModel {
    val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
    val debugSettingsManager = DebugSettingsManager(storage)
    return ViewerViewModel(
        songRepository = RealSongRepository(
            songDataSource = stub<SongDataSource>(
                "getOneById" to { (id) -> songs.find { it.id == id }?.let(::MutableStateFlow) ?: emptyFlow() },
                fallback = NOTHING,
            ),
            songAliasDataSource = stub<SongAliasDataSource>(fallback = NOTHING),
            alternateSettingDataSource = stub<AlternateSettingDataSource>(
                "isAlternateSelected" to { flowOf(false) },
                fallback = NOTHING,
            ),
        ),
        setlistRepository = FakeSetlistRepository(setlistEntries),
        sheetRetention = stub<SheetRetention>(
            "getRetained" to { emptyFlow<List<Any>>() },
            "getUpdatesLanded" to { emptyFlow<Long>() },
            fallback = NOTHING,
        ),
        songHistoryRepository = RealSongHistoryRepository(
            songHistoryDataSource = stub<SongHistoryDataSource>(fallback = NOTHING),
            gamePlayCountDataSource = stub<GamePlayCountDataSource>(fallback = NOTHING),
            composerPlayCountDataSource = stub<ComposerPlayCountDataSource>(fallback = NOTHING),
            songPlayCountDataSource = stub<SongPlayCountDataSource>(fallback = NOTHING),
            tagValuePlayCountDataSource = stub<TagValuePlayCountDataSource>(fallback = NOTHING),
            gameDataSource = stub<GameDataSource>(fallback = NOTHING),
            composerDataSource = stub<ComposerDataSource>(fallback = NOTHING),
            tagValueDataSource = stub<TagValueDataSource>(fallback = NOTHING),
            songDataSource = stub<SongDataSource>(fallback = NOTHING),
            coroutineScope = backgroundScope,
            dispatchers = dispatchers,
            hatchet = RecordingHatchet(),
            songCatalogChanges = flowOf(0L),
            gameCatalogChanges = flowOf(0L),
            composerCatalogChanges = flowOf(0L),
        ),
        urlInfoProvider = UrlInfoProvider(
            environmentManager = EnvironmentManager(storage, Environment.entries, Environment.PROD),
            partManager = SelectedPartManager(storage),
            debugSettingsManager = debugSettingsManager,
            coroutineScope = backgroundScope,
            dispatchers = dispatchers,
        ),
        generalSettingsManager = GeneralSettingsManager(storage),
        sheetScrollManager = SheetScrollManager(storage),
        wakeLockManager = wakeLockManager,
        timerScale = timerScale,
        hatchet = RecordingHatchet(),
        telemetry = telemetry,
        dispatchers = dispatchers,
        delayManager = NoDelayManager,
        eventDispatcher = RecordingEventDispatcher(events, sinks),
        showDebugProvider = ShowDebugProvider(debugSettingsManager, backgroundScope, dispatchers),
        args = args,
    )
}

/** A Song of Game, by [id], with [pageCount] Pages and no alternate or lyric Pages. */
internal fun testSong(id: Long, name: String = "Song $id", pageCount: Int = 2) = Song(
    id = id,
    name = name,
    filename = "Game - $name",
    gameId = 2L,
    gameName = "Game",
    game = null,
    hasVocals = false,
    pageCount = pageCount,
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

/** Whatever the data layer is asked for that a test didn't set up: nothing. */
private val NOTHING: (String) -> Any? = { emptyFlow<Nothing>() }

/** Every Setlist holds [entries]; edits are ignored. */
private class FakeSetlistRepository(private val entries: List<SetlistEntry>) : SetlistRepository {
    override fun getAll(): Flow<List<Setlist>> = flowOf(emptyList())

    override fun getSetlist(id: Long): Flow<Setlist?> = flowOf(null)

    override fun getEntries(setlistId: Long): Flow<List<SetlistEntry>> = MutableStateFlow(entries)

    override suspend fun createSetlist(defaultName: (Int) -> String): Long = error("unused")

    override suspend fun createSetlistWithSong(songId: Long, defaultName: (Int) -> String): Setlist =
        error("unused")

    override suspend fun addEntry(setlistId: Long, songId: Long) = Unit

    override suspend fun rename(id: Long, name: String) = Unit

    override suspend fun reorderEntries(setlistId: Long, entryIdsInOrder: List<Long>) = Unit

    override suspend fun removeEntry(setlistId: Long, entryId: Long) = Unit

    override suspend fun delete(id: Long) = Unit
}

private class RecordingEventDispatcher(
    private val events: MutableList<SageEvent>,
    private val sinks: MutableList<EventSink>,
) : EventDispatcher {
    override val sendEvent: (SageEvent) -> Unit = { events += it }
    override fun addEventSink(sink: EventSink) {
        if (sink !in sinks) sinks += sink
    }

    override fun removeEventSink(sink: EventSink) {
        sinks -= sink
    }
}

private val NoWakeLockManager = object : WakeLockManager {
    override fun keepScreenOn(owner: Any) = Unit

    override fun allowScreenOff(owner: Any) = Unit
}

/** A [WakeLockManager] with the same single-owner rule as the real one, recording its calls. */
internal class RecordingWakeLockManager : WakeLockManager {
    private var owner: Any? = null
    val keepOwners = mutableListOf<Any>()

    val isOn: Boolean get() = owner != null
    val currentOwner: Any? get() = owner
    val keeps: Int get() = keepOwners.size
    val releases: Int get() = releasedOwners.size
    private val releasedOwners = mutableListOf<Any>()

    override fun keepScreenOn(owner: Any) {
        keepOwners += owner
        this.owner = owner
    }

    override fun allowScreenOff(owner: Any) {
        releasedOwners += owner
        if (this.owner === owner) this.owner = null
    }
}

/** A [Storage] whose keep-screen-on setting may be loaded at a chosen moment, as a slow disk would. */
internal class DelayedKeepScreenOnStorage(
    private val delegate: Storage = FakeStorage(),
) : Storage by delegate {
    private val keepScreenOn = MutableSharedFlow<String?>(replay = 1)

    fun load(value: Boolean) {
        keepScreenOn.tryEmit(value.toString())
    }

    override fun savedStringFlow(key: String): Flow<String?> =
        if (key == KEEP_SCREEN_ON_KEY) keepScreenOn else delegate.savedStringFlow(key)

    override fun saveString(key: String, value: String) {
        if (key == KEEP_SCREEN_ON_KEY) keepScreenOn.tryEmit(value) else delegate.saveString(key, value)
    }

    private companion object {
        const val KEEP_SCREEN_ON_KEY = "setting.general.screen"
    }
}

private val NoDelayManager = object : DelayManager {
    override fun shouldDelay() = false
}
