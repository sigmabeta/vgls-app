package com.vgleadsheets.downloader

import okio.BufferedSink
import okio.Path

/**
 * The shared PDF store, one [SheetFile] at a time, at the paths the viewer and ordinary Offline marks
 * use. A file only ever appears at its path whole and readable: a download goes to a temporary file
 * beside it, is checked, and is then moved into place in one step. A failed or cancelled download
 * deletes its temporary file and leaves whatever was at the path before untouched.
 *
 * Where the old copy cannot be replaced because something has it open (on Windows), the new one
 * lands beside it as a newer version, which [pathOf] names from then on; the store deletes the copy
 * it superseded once nothing holds it.
 */
interface SheetFileStore {
    /**
     * Where [file]'s copy to read lives in the store: its newest version, or where its first copy goes
     * when it has none. Blocking file IO.
     */
    fun pathOf(file: SheetFile): Path

    /** The file that lives at [path] in the store, or null when [path] is not where a Sheet lives. */
    fun fileAt(path: Path): SheetFile?

    /** Every Sheet in the store, whole or not; never a download's temporary file. Blocking file IO. */
    fun storedFiles(): List<SheetFile>

    /** True when [file] is in the store and reads as a PDF. Blocking file IO. */
    fun isReadable(file: SheetFile): Boolean

    /**
     * Makes sure [file] is in the store and readable, downloading it only when it is not. Returns
     * true when it was downloaded. Throws when the download fails or is not a readable PDF.
     */
    suspend fun ensure(file: SheetFile): Boolean

    /**
     * Downloads [file] even when the store already has it, and replaces the old copy only once the
     * new one is whole and readable. Throws, keeping the old copy, when it is not.
     */
    suspend fun download(file: SheetFile)

    /** Deletes [file] from the store, waiting for any download of it to finish first. */
    suspend fun delete(file: SheetFile)

    /**
     * Deletes [file] only if [unwanted] says so when asked: after any download of it has finished,
     * and while no other download or delete of it can start, so nothing that lands or changes in
     * between is lost. Returns whether it deleted. [unwanted] must not call this store for [file].
     */
    suspend fun deleteIf(file: SheetFile, unwanted: suspend () -> Boolean): Boolean

    /**
     * [deleteIf] without waiting: while a download or delete of [file] is under way, returns false at
     * once and leaves it, for a later caller to decide.
     */
    suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean): Boolean

    /** Deletes every file of the Song whose Sheets are stored under [fileName]. Blocking file IO. */
    fun deleteAll(fileName: String)

    /**
     * Deletes what downloads cut short (by a crash or a killed process) left behind, and the older
     * copies newer versions superseded that nothing holds any more. Blocking file IO.
     */
    fun clearInterruptedDownloads()
}

/** Where a [SheetFileStore] gets a Sheet's bytes from: the server, in the app. */
fun interface SheetFetcher {
    /** Writes [file]'s bytes to [sink]. Throws when they cannot be had. */
    suspend fun fetch(file: SheetFile, sink: BufferedSink)
}

/** A downloaded Sheet that is not a readable PDF (empty, or an error page). */
class UnreadableSheetException(message: String) : Exception(message)
