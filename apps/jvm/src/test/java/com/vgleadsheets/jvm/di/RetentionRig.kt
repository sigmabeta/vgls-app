package com.vgleadsheets.jvm.di

import com.vgleadsheets.repository.RetainingSheetRetention
import com.vgleadsheets.conversion.android.converter.ComposerAliasConverter
import com.vgleadsheets.conversion.android.converter.ComposerConverter
import com.vgleadsheets.conversion.android.converter.GameAliasConverter
import com.vgleadsheets.conversion.android.converter.GameConverter
import com.vgleadsheets.conversion.android.converter.OfflineComposerConverter
import com.vgleadsheets.conversion.android.converter.OfflineGameConverter
import com.vgleadsheets.conversion.android.converter.OfflineSongConverter
import com.vgleadsheets.conversion.android.converter.OfflineUpdateResultConverter
import com.vgleadsheets.conversion.android.converter.SongAliasConverter
import com.vgleadsheets.conversion.android.converter.SongConverter
import com.vgleadsheets.conversion.android.converter.TagKeyConverter
import com.vgleadsheets.conversion.android.converter.TagValueConverter
import com.vgleadsheets.conversion.android.di.DataSourceModule
import com.vgleadsheets.database.android.VglsDatabase
import com.vgleadsheets.database.source.PendingSheetChange
import com.vgleadsheets.database.source.PendingSheetChangeDataSource
import com.vgleadsheets.downloader.SheetFetcher
import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.SongChange
import com.vgleadsheets.downloader.StorageDirectoryProvider
import com.vgleadsheets.downloader.VerifiedSheetFileStore
import com.vgleadsheets.model.Part
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.network.model.ApiDigest
import com.vgleadsheets.network.model.ApiSong
import com.vgleadsheets.network.model.VglsApiGame
import com.vgleadsheets.repository.DbUpdater
import com.vgleadsheets.repository.KeptSongs
import com.vgleadsheets.repository.OfflineRepository
import com.vgleadsheets.repository.RealOfflineRepository
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.repository.di.RepositoryModule
import com.vgleadsheets.offline.OfflineDownloader
import com.vgleadsheets.offline.SetlistUpkeep
import com.vgleadsheets.repository.RealSetlistOfflineRepository
import com.vgleadsheets.repository.SongFileNames
import com.vgleadsheets.repository.SongLookup
import com.vgleadsheets.testing.OpenFilesFileSystem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.logging.BasicHatchet
import okio.BufferedSink
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The app's Sheet keeping over real files and databases: the catalog and user-content databases on
 * disk, the verified Sheet store over a temporary directory, a catalog refresh fed by a [publish]ed
 * digest, and a PDF server whose Sheets have as many Pages as a spec says. [restart] closes the
 * user-content database and builds the store and its keepers again over the same files, as a new
 * process would. A file a spec [holdOpen]s can be neither replaced nor deleted, as on Windows while a
 * reader shows it.
 */
class RetentionRig(root: File) : Closeable {
    val server = PdfServer()
    private val clock = StepClock()
    private val dispatchers = Dispatchers.IO.let { SageDispatchers(it, it, it, it) }
    private val catalog: VglsDatabase = JvmDatabaseModule.provideVglsDatabase(File(root, "catalog").apply { mkdirs() })
    private val storedPendingChanges = DataSourceModule.pendingSheetChangeDataSource(catalog.pendingSheetChangeDao())
    private val pendingChanges = object : PendingSheetChangeDataSource {
        override suspend fun getAll(): List<PendingSheetChange> {
            if (pendingReadsFail || failNextPendingRead) {
                failNextPendingRead = false
                throw IOException("Pending changes are unreadable.")
            }
            return storedPendingChanges.getAll()
        }

        override suspend fun insert(changes: List<PendingSheetChange>) = storedPendingChanges.insert(changes)

        override suspend fun remove(ids: Collection<Long>) {
            if (pendingRemovesFail) throw IOException("Pending changes could not be cleared.")
            storedPendingChanges.remove(ids)
        }
    }
    private val userContentFile = File(root, "user-content")
    private val storageDirectory: Path = File(root, "files").apply { mkdirs() }.toOkioPath()
    private var digest = ApiDigest(composers = emptyList(), games = emptyList())

    /** The store's file system: the real one, refusing what Windows refuses for a file a reader has open. */
    private val files = OpenFilesFileSystem(FileSystem.SYSTEM)

    val songs = DataSourceModule.songDataSource(SongConverter(), catalog.songDao())

    var userContent: UserContentStore = UserContentStore.open(userContentFile, clock)
        private set

    var store: VerifiedSheetFileStore = newStore()
        private set

    var offlineRepository: OfflineRepository = newOfflineRepository()
        private set

    /** Runs the updates the retention starts in the background; cancelled on [close]. */
    private val updates = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Everything that may be reading the databases when the rig closes them. */
    private val background = mutableListOf(updates)

    /** Whether the app is in the foreground; background Sheet updates and the upkeep only run while it is. */
    val foreground = MutableStateFlow(true)

    var retention: SheetRetention = newRetention()
        private set

    val songRepository: SongRepository
        get() = RepositoryModule.provideSongRepository(
            songs,
            DataSourceModule.songAliasDataSource(SongAliasConverter(), catalog.songAliasDao()),
            DataSourceModule.alternateSettingDataSource(userContent.database.alternateSettingDao()),
        )

    /** What the server's catalog says from now on: these Songs, all in one Game. */
    fun publish(vararg songs: ApiSong) {
        digest = ApiDigest(
            composers = emptyList(),
            games = listOf(VglsApiGame(game_id = GAME_ID, game_name = GAME_NAME, songs = songs.toList())),
        )
    }

    /** While true, the retention cannot read pending catalog changes. */
    @Volatile
    var pendingReadsFail = false

    /** While true, the next pending catalog changes read fails, then clears. */
    @Volatile
    var failNextPendingRead = false

    /** While true, applied pending catalog changes cannot be removed. */
    @Volatile
    var pendingRemovesFail = false

    /** Every pending catalog change still stored, oldest first. */
    suspend fun pendingSheetChangeRows(): List<PendingSheetChange> = storedPendingChanges.getAll()

    private val refreshes = MutableStateFlow(0)

    /**
     * Runs a catalog refresh to the end against the [publish]ed digest, handing the Songs it changed
     * to [retention] (the rig's own unless a spec stands in for it).
     */
    suspend fun refresh(retention: SheetRetention = this.retention) {
        check(updater(retention).refresh().first()) { "The catalog refresh did not complete." }
        refreshes.update { it + 1 }
    }

    /**
     * Starts a catalog refresh against the [publish]ed digest and cancels it once it has committed,
     * before it hands the Songs it changed to [retention]: the changes are left recorded as pending.
     */
    suspend fun cancelRefreshAfterCommit() {
        val committed = CompletableDeferred<Unit>()
        val held = CompletableDeferred<Unit>()
        val retention = retention
        val heldRetention = object : SheetRetention by retention {
            override suspend fun catalogChanged(changes: List<SongChange>) {
                committed.complete(Unit)
                held.await()
                retention.catalogChanged(changes)
            }
        }
        coroutineScope {
            val refresh = async(Dispatchers.IO) { refresh(heldRetention) }
            withTimeout(COMMIT_AWAIT_MS) { committed.await() }
            refresh.cancelAndJoin()
        }
    }

    /**
     * The kept Setlists' upkeep as the apps build it, always online and gated by [foreground]. It runs
     * in [scope], which [restart] and [close] stop.
     */
    fun upkeep(scope: CoroutineScope) = SetlistUpkeep(
        repository = RealSetlistOfflineRepository(
            userContent.setlistUpkeep,
            SongLookup(songs::getOneByIdOrNull),
            clock,
            catalogChanges = songs.getHighestId(),
            catalogRefreshes = refreshes,
        ),
        store = store,
        retention = retention,
        networkStatusProvider = object : NetworkStatusProvider {
            override val status = MutableStateFlow(NetworkStatus.ONLINE)

            override suspend fun checkApiAvailability() = Unit
        },
        foreground = foreground,
        scope = scope.also { background += it },
        dispatchers = dispatchers,
        hatchet = BasicHatchet(),
    )

    /** The offline downloader as the apps build it, refreshing the catalog first. */
    fun offlineDownloader() = OfflineDownloader(
        offlineRepo = offlineRepository,
        sheetRetention = retention,
        threeTenTime = clock,
        hatchet = BasicHatchet(),
        refreshCatalog = {
            refresh()
            true
        },
    )

    /** Saves a Setlist with [songId] as its only entry and keeps it offline; returns its id. */
    suspend fun keepInSetlist(songId: Long): Long {
        val id = userContent.setlists.createSetlistWithSong(songId) { "Setlist $it" }.id
        userContent.setlistOffline.keep(id)
        return id
    }

    /** Gives [songId] an ordinary Offline mark. */
    suspend fun markOffline(songId: Long) = offlineRepository.addOfflineSong(songId)

    /** The Pages in the PDF at [file]'s place in the store. */
    fun pagesOf(file: SheetFile): Int = pagesIn(store.pathOf(file))

    fun exists(file: SheetFile) = FileSystem.SYSTEM.exists(store.pathOf(file))

    /** Overwrites [file] in the store with bytes that are not a PDF. */
    fun corrupt(file: SheetFile) = FileSystem.SYSTEM.write(store.pathOf(file)) { writeUtf8("<html>Not found</html>") }

    /** Leaves a download's temporary file beside [file], as a process killed mid-download does. */
    fun leaveInterruptedDownload(file: SheetFile): Path {
        val partial = store.pathOf(file).let { it.parent!! / "${it.name}.cut${VerifiedSheetFileStore.TEMP_SUFFIX}" }
        FileSystem.SYSTEM.createDirectories(partial.parent!!)
        FileSystem.SYSTEM.write(partial) { writeUtf8("%PDF-1.4\n") }
        return partial
    }

    fun restart() {
        stopBackgroundWork()
        userContent.close()
        userContent = UserContentStore.open(userContentFile, clock)
        store = newStore()
        offlineRepository = newOfflineRepository()
        retention = newRetention()
    }

    /** Test hook run at the start of [close], before any database is closed. */
    @Volatile
    var onClose: (() -> Unit)? = null

    /** When non-null, [close] throws it after closing its databases. */
    @Volatile
    var closeFailure: Throwable? = null

    override fun close() {
        onClose?.invoke()
        stopBackgroundWork()
        userContent.close()
        catalog.close()
        closeFailure?.let { throw it }
    }

    /**
     * Cuts the background work off and waits until it has stopped: closing a database while a query
     * runs in it crashes the JVM in SQLite's native code.
     */
    private fun stopBackgroundWork() = runBlocking {
        background.flatMap { it.coroutineContext.job.children }.forEach { it.cancelAndJoin() }
    }

    /** Opens [path] as a reader would on Windows: until [closeAll], it can be neither replaced nor deleted. */
    fun holdOpen(path: Path) {
        files.open += path
    }

    /** Closes every file [holdOpen] opened. */
    fun closeAll() = files.open.clear()

    private fun newStore() = VerifiedSheetFileStore(
        files,
        object : StorageDirectoryProvider {
            override fun getStorageDirectory() = storageDirectory
        },
        server,
    )

    private fun newOfflineRepository(): RealOfflineRepository {
        val composers = DataSourceModule.composerDataSource(ComposerConverter(), catalog.composerDao())
        val games = DataSourceModule.gameDataSource(GameConverter(), catalog.gameDao())
        return RealOfflineRepository(
            songs,
            composers,
            games,
            DataSourceModule.offlineSongDataSource(userContent.database.offlineSongDao(), OfflineSongConverter()),
            DataSourceModule.offlineComposerDataSource(
                userContent.database.offlineComposerDao(),
                OfflineComposerConverter(),
            ),
            DataSourceModule.offlineGameDataSource(userContent.database.offlineGameDao(), OfflineGameConverter()),
            DataSourceModule.offlineUpdateResultDataSource(catalog.offlineUpdateDao(), OfflineUpdateResultConverter()),
            DataSourceModule.dbstatsDataSource(catalog.dbStatisticsDao()),
            clock,
            songCatalogChanges = songs.getHighestId(),
            composerCatalogChanges = composers.getHighestId(),
            gameCatalogChanges = games.getHighestId(),
        )
    }

    /** While true, the retention's deletes fail, as deleting a file another process has open does on Windows. */
    @Volatile
    var deletesFail = false

    private fun newRetention(): SheetRetention = RetainingSheetRetention(
        store = object : SheetFileStore by store {
            override suspend fun delete(file: SheetFile) = unlessDeletesFail(file) { store.delete(file) }

            override suspend fun deleteIf(file: SheetFile, unwanted: suspend () -> Boolean): Boolean =
                unlessDeletesFail(file) { store.deleteIf(file, unwanted) }

            override suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean): Boolean =
                unlessDeletesFail(file) { store.deleteIfIdle(file, unwanted) }

            override fun deleteAll(fileName: String) {
                if (deletesFail) throw IOException("$fileName is open in another process.")
                store.deleteAll(fileName)
            }
        },
        records = userContent.retainedSheets,
        pendingChanges = pendingChanges,
        protectedSongs = KeptSongs(
            DataSourceModule.offlineSongDataSource(userContent.database.offlineSongDao(), OfflineSongConverter()),
            DataSourceModule.offlineGameDataSource(userContent.database.offlineGameDao(), OfflineGameConverter()),
            DataSourceModule.offlineComposerDataSource(
                userContent.database.offlineComposerDao(),
                OfflineComposerConverter(),
            ),
            songs,
            userContent.setlistUpkeep,
        ),
        fileNames = SongFileNames(songs),
        timeProvider = clock,
        hatchet = BasicHatchet(),
        updates = updates,
        foreground = foreground,
    )

    /** Runs the store's delete [block], or fails as it would while [deletesFail]. */
    private inline fun <T> unlessDeletesFail(file: SheetFile, block: () -> T): T {
        if (deletesFail) throw IOException("$file is open in another process.")
        return block()
    }

    private fun updater(retention: SheetRetention): DbUpdater = RepositoryModule.provideDbUpdater(
        vglsApi = object : VglsApi {
            override suspend fun getDigest() = digest

            override suspend fun getLastUpdateTime() = error("Not asked for by a refresh.")
        },
        transactionDao = catalog.transactionDao(),
        threeTenTime = clock,
        dispatchers = dispatchers,
        hatchet = BasicHatchet(),
        composerAliasDataSource = DataSourceModule.composerAliasDataSource(
            ComposerAliasConverter(),
            catalog.composerAliasDao(),
        ),
        composerDataSource = DataSourceModule.composerDataSource(ComposerConverter(), catalog.composerDao()),
        dbStatisticsDataSource = DataSourceModule.dbstatsDataSource(catalog.dbStatisticsDao()),
        gameAliasDataSource = DataSourceModule.gameAliasDataSource(GameAliasConverter(), catalog.gameAliasDao()),
        gameDataSource = DataSourceModule.gameDataSource(GameConverter(), catalog.gameDao()),
        songDataSource = songs,
        tagKeyDataSource = DataSourceModule.tagKeyDataSource(TagKeyConverter(), catalog.tagKeyDao()),
        tagValueDataSource = DataSourceModule.tagValueDataSource(TagValueConverter(), catalog.tagValueDao()),
        songAliasDataSource = DataSourceModule.songAliasDataSource(SongAliasConverter(), catalog.songAliasDao()),
        sheetRetention = retention,
        pendingSheetChangeDataSource = pendingChanges,
    )

    /**
     * Serves each Sheet as a small, real PDF with as many Pages as [pages] says for its file name (1
     * when it says nothing), fails every download while [failing], cuts each short while [cutShort],
     * and holds each while a spec [hold]s them.
     */
    class PdfServer : SheetFetcher {
        val pages: MutableMap<String, Int> = ConcurrentHashMap()

        /** Every Sheet asked for, in order, whether it then arrived or not. */
        val fetches: MutableList<SheetFile> = CopyOnWriteArrayList()

        @Volatile
        var failing = false

        /** While true, each Sheet arrives cut short: its start without its end. */
        @Volatile
        var cutShort = false

        @Volatile
        private var gate: CompletableDeferred<Unit>? = null

        /** Makes downloads wait until [release]; one that is never released never completes. */
        fun hold() {
            gate = CompletableDeferred()
        }

        fun release() {
            gate?.complete(Unit)
            gate = null
        }

        override suspend fun fetch(file: SheetFile, sink: BufferedSink) {
            fetches += file
            gate?.await()
            if (failing) throw IOException("The PDF server failed $file.")
            val pdf = pdfWithPages(pages[file.fileName] ?: 1)
            sink.writeUtf8(if (cutShort) pdf.take(pdf.length / 2) else pdf)
        }
    }

    companion object {
        const val GAME_ID = 2L
        const val GAME_NAME = "Game"

        /** How long [cancelRefreshAfterCommit] waits for the refresh to commit. */
        const val COMMIT_AWAIT_MS = 10_000L

        /**
         * A Song with no vocals: kept offline as one Sheet per instrument part, and one more for each
         * part's alternate when it has [altPageCount] alternate Pages.
         */
        fun apiSong(id: Long, filename: String, pageCount: Int, lastModified: String, altPageCount: Int = 0) = ApiSong(
            id = id,
            filename = filename,
            parts = Part.entries.minus(Part.VOCAL).map { it.apiId }.toSet(),
            name = "Tune $id",
            pageCount = pageCount,
            altPageCount = altPageCount,
            lyricsPageCount = 0,
            composers = emptyList(),
            tags = emptyMap(),
            lastModified = lastModified,
        )

        /** Part C's plain Sheet in the file [fileName]. */
        fun partC(fileName: String) = SheetFile(fileName, Part.C.apiId, isAlternate = false)

        fun pdfWithPages(count: Int) = listOf(
            "%PDF-1.4",
            "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj",
            "2 0 obj << /Type /Pages /Count $count >> endobj",
            "trailer << /Root 1 0 R >>",
            "%%EOF",
        ).joinToString(separator = "\n", postfix = "\n")

        fun pagesIn(path: Path): Int = FileSystem.SYSTEM.read(path) { readUtf8() }
            .let { Regex("/Count (\\d+)").find(it) }
            ?.groupValues?.get(1)?.toInt()
            ?: error("$path is not one of the server's PDFs.")
    }
}

/**
 * Runs [block] with this rig and closes it afterwards, first cancelling and joining the coroutines the
 * test started in its own job: closing the databases while those jobs still use them would hide the
 * failure, such as a timeout, that ended the test. A failure from cancelling those jobs or closing
 * is attached to the test's own failure, as [AutoCloseable.use] does.
 */
@Suppress("TooGenericExceptionCaught") // a close failure must be attached to the test's own failure
suspend fun <R> RetentionRig.use(block: suspend (RetentionRig) -> R): R {
    val testJob = currentCoroutineContext()[Job]
    var outcome: Result<R>? = null
    var cleanupFailure: Throwable? = null
    try {
        outcome = Result.success(block(this))
    } catch (e: Throwable) {
        outcome = Result.failure(e)
    } finally {
        withContext(NonCancellable) {
            try {
                testJob?.children?.toList()?.forEach { it.cancelAndJoin() }
            } catch (e: Throwable) {
                cleanupFailure = e
            }
            try {
                close()
            } catch (e: Throwable) {
                cleanupFailure?.addSuppressed(e) ?: run { cleanupFailure = e }
            }
        }
    }
    val result = checkNotNull(outcome)
    val failure = result.exceptionOrNull()
    if (failure != null) {
        cleanupFailure?.let(failure::addSuppressed)
        throw failure
    }
    cleanupFailure?.let { throw it }
    return result.getOrThrow()
}
