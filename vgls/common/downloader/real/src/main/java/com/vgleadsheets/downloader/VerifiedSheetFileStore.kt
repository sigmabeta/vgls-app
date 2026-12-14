package com.vgleadsheets.downloader

import com.vgleadsheets.downloader.FileUtils.fileReference
import com.vgleadsheets.repository.Turns
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.buffer
import okio.use
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * The [SheetFileStore] over the app's storage directory, safe for several callers at once.
 *
 * A download streams into a temporary file of its own (`<target>.<unique>`[TEMP_SUFFIX]) beside the
 * target, so the final move stays on one filesystem. The temporary file is checked to be a whole PDF
 * (see [isReadable]) and then atomically moved over the target. Anything that stops it first (an
 * error, an unreadable response, cancellation) deletes the temporary file and leaves the target as
 * it was. Downloads, ensures and deletes of one target take turns, so a Sheet is never fetched twice
 * at once. The turns take no lock: which targets are busy is state only [confined] touches, kept only
 * while a target is busy.
 *
 * A Sheet can have more than one copy on disk. On Windows a file another reader has open can be
 * neither replaced nor deleted, so when the move over the target fails while the target is there,
 * the download lands beside it as the next version (`<part>[ alt] (<n>).pdf`) instead. The highest
 * version is the Sheet's copy: [pathOf], [isReadable] and every later download use it. The older
 * versions it superseded are deleted as soon as nothing holds them: right after the landing, at the
 * Sheet's next ensure or download, and by [clearInterruptedDownloads]; a delete that fails leaves the
 * older copy, still whole, for the next of those. Elsewhere the move never fails over an open file,
 * so a Sheet keeps the one plain copy it always had.
 *
 * A catalog refresh can delete a Song's files while they are read ([deleteAll]), so reading a file
 * that disappears counts as "not readable", never as an error.
 *
 * @param confined keeps the turns, one coroutine at a time (`limitedParallelism(1)`).
 */
class VerifiedSheetFileStore(
    private val fileSystem: FileSystem,
    private val storageDirectoryProvider: StorageDirectoryProvider,
    private val fetcher: SheetFetcher,
    confined: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
) : SheetFileStore {
    private val turns = Turns<Path>(confined)

    /** The temporary files of downloads running now, so [clearInterruptedDownloads] leaves them. */
    private val activeTemporaryFiles: MutableSet<Path> = ConcurrentHashMap.newKeySet()

    /** The Sheet's newest copy (see the class), or where its first copy goes when it has none. */
    @Suppress("SwallowedException") // a directory that can't be listed has no versions to choose from
    override fun pathOf(file: SheetFile): Path = try {
        versionsOf(file).lastOrNull()?.path
    } catch (e: IOException) {
        null
    } ?: plainPathOf(file)

    /** Read back from the path's Song directory and file name; null unless it names a copy of a Sheet. */
    override fun fileAt(path: Path): SheetFile? = copyAt(path)?.file

    @Suppress("SwallowedException") // a directory that vanished or can't be read lists nothing
    override fun storedFiles(): List<SheetFile> = try {
        val pdfs = storageDirectoryProvider.getStorageDirectory() / PDFS
        fileSystem.listOrNull(pdfs).orEmpty()
            .flatMap { fileSystem.listOrNull(it).orEmpty() }
            .mapNotNull(::fileAt)
            .distinct()
    } catch (e: IOException) {
        emptyList()
    }

    /**
     * Whether the Sheet is on disk as a whole PDF: it starts with `%PDF-` and has `%%EOF` within its
     * last [TAIL_BYTES] bytes, which a file cut short by an interrupted write does not.
     */
    override fun isReadable(file: SheetFile) = isReadablePdf(pathOf(file))

    override suspend fun ensure(file: SheetFile): Boolean = turns.take(plainPathOf(file)) {
        if (isReadable(file)) {
            deleteSuperseded(file)
            false
        } else {
            downloadInTurn(file)
            true
        }
    }

    override suspend fun download(file: SheetFile) = turns.take(plainPathOf(file)) { downloadInTurn(file) }

    override suspend fun delete(file: SheetFile) = turns.take(plainPathOf(file)) { deleteEveryCopy(file) }

    override suspend fun deleteIf(file: SheetFile, unwanted: suspend () -> Boolean) =
        turns.take(plainPathOf(file)) { deleteInTurn(file, unwanted) }

    override suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean): Boolean =
        turns.takeIfFree(plainPathOf(file)) { deleteInTurn(file, unwanted) } ?: false

    /** How many targets a download or delete holds or waits for now. */
    internal suspend fun busyTargets(): Int = turns.busyKeys()

    private suspend fun deleteInTurn(file: SheetFile, unwanted: suspend () -> Boolean): Boolean =
        unwanted().also { if (it) deleteEveryCopy(file) }

    /**
     * Deletes the Sheet's copies oldest first, so a copy that cannot be deleted (open, on Windows)
     * stops it with the newer copies still there: what is left is never older than what went.
     */
    private fun deleteEveryCopy(file: SheetFile) {
        versionsOf(file).forEach { fileSystem.delete(it.path, mustExist = false) }
    }

    /**
     * Deletes the older copies the Sheet's newest one superseded, while the newest is readable; one
     * that cannot be deleted now (open, on Windows) is left for the next try.
     */
    @Suppress("SwallowedException") // an older copy left behind is deleted on a later try
    private fun deleteSuperseded(file: SheetFile) {
        try {
            val copies = versionsOf(file)
            if (copies.size < 2 || !isReadablePdf(copies.last().path)) return
            copies.dropLast(1).forEach { older ->
                try {
                    fileSystem.delete(older.path, mustExist = false)
                } catch (e: IOException) {
                    // Still open somewhere; it stays whole until a later try deletes it.
                }
            }
        } catch (e: IOException) {
            // The Song's directory changed underneath; a later try looks again.
        }
    }

    /** Where the Sheet's plain copy (version 0) lives: the path it had before there were versions. */
    private fun plainPathOf(file: SheetFile): Path = fileReference(
        storageDirectoryProvider.getStorageDirectory(),
        file.fileName,
        file.partApiId,
        file.isAlternate,
    )

    /** Where version [version] of the Sheet lives: its plain path for 0, else `<part>[ alt] (<n>).pdf`. */
    private fun versionPathOf(file: SheetFile, version: Int): Path {
        val plain = plainPathOf(file)
        if (version == 0) return plain
        val stem = plain.name.removeSuffix(PDF_EXTENSION)
        return checkNotNull(plain.parent) { "A store path always has a Song directory." } /
            "$stem ($version)$PDF_EXTENSION"
    }

    /** The Sheet's copies on disk, oldest first. Throws when its directory can't be listed. */
    private fun versionsOf(file: SheetFile): List<Copy> {
        val directory = checkNotNull(plainPathOf(file).parent) { "A store path always has a Song directory." }
        return fileSystem.listOrNull(directory).orEmpty()
            .mapNotNull(::copyAt)
            .filter { it.file == file }
            .sortedBy { it.version }
    }

    /** The copy of a Sheet at [path], or null unless [path] is exactly where one of its versions lives. */
    private fun copyAt(path: Path): Copy? {
        val songDirectory = path.parent?.takeIf { it.parent == storageDirectoryProvider.getStorageDirectory() / PDFS }
        val stem = path.name.removeSuffix(PDF_EXTENSION)
        val numbered = VERSIONED.matchEntire(stem)
        val version = if (numbered == null) 0 else numbered.groupValues[2].toIntOrNull()
        if (songDirectory == null || version == null) return null
        val unversioned = numbered?.groupValues?.get(1) ?: stem
        val isAlternate = unversioned.endsWith(true.altSuffix())
        val file = SheetFile(songDirectory.name, unversioned.removeSuffix(true.altSuffix()), isAlternate)
        return Copy(file, version, path).takeIf { versionPathOf(file, version) == path }
    }

    /** Version [version] of [file], at [path]. */
    private data class Copy(val file: SheetFile, val version: Int, val path: Path)

    override fun deleteAll(fileName: String) {
        val songDirectory = storageDirectoryProvider.getStorageDirectory() / PDFS / fileName
        fileSystem.deleteRecursively(songDirectory, mustExist = false)
    }

    /**
     * Removes temporary files left by downloads that stopped without cleaning up (the process died),
     * and the older copies of Sheets whose newer version landed beside them while they were open.
     * Leaves alone the files of downloads still running, everything that is not a regular file, a
     * copy still open, and any entry that changes underneath it.
     */
    override fun clearInterruptedDownloads() {
        sweep(storageDirectoryProvider.getStorageDirectory() / PDFS)
        storedFiles().forEach(::deleteSuperseded)
    }

    @Suppress("TooGenericExceptionCaught") // rethrown: the temporary file goes whatever stopped the download
    private suspend fun downloadInTurn(file: SheetFile) {
        val copies = versionsOf(file)
        val target = copies.lastOrNull()?.path ?: plainPathOf(file)
        val directory = checkNotNull(target.parent) { "A store path always has a Song directory." }
        fileSystem.createDirectories(directory)
        val partial = directory / "${target.name}.${UUID.randomUUID()}$TEMP_SUFFIX"
        activeTemporaryFiles += partial
        try {
            fileSystem.sink(partial).buffer().use { sink -> fetcher.fetch(file, sink) }
            if (!isReadablePdf(partial)) {
                throw UnreadableSheetException("The download of $file is not a readable PDF.")
            }
            land(partial, target, next = versionPathOf(file, (copies.lastOrNull()?.version ?: 0) + 1))
        } catch (e: Throwable) {
            fileSystem.delete(partial, mustExist = false)
            throw e
        } finally {
            activeTemporaryFiles -= partial
        }
        deleteSuperseded(file)
    }

    /**
     * Moves the checked download at [partial] over [target]. When that fails with [target] there (on
     * Windows, a reader has it open), lands it at [next] instead, the newer version beside it; when
     * that fails too, throws the first failure.
     */
    private fun land(partial: Path, target: Path, next: Path) {
        try {
            fileSystem.atomicMove(partial, target)
        } catch (e: IOException) {
            if (!fileSystem.exists(target)) throw e
            try {
                fileSystem.atomicMove(partial, next)
            } catch (again: IOException) {
                e.addSuppressed(again)
                throw e
            }
        }
    }

    @Suppress("SwallowedException") // a path that vanished or can't be read is simply skipped
    private fun sweep(directory: Path) {
        val entries = try {
            fileSystem.listOrNull(directory)
        } catch (e: IOException) {
            null
        }
        entries.orEmpty().forEach { entry ->
            try {
                val metadata = fileSystem.metadataOrNull(entry)
                when {
                    metadata == null -> Unit
                    metadata.isDirectory -> sweep(entry)
                    metadata.isRegularFile && isAbandoned(entry) -> fileSystem.delete(entry, mustExist = false)
                }
            } catch (e: IOException) {
                // Changed underneath the sweep (deleted, replaced); the next sweep looks again.
            }
        }
    }

    private fun isAbandoned(path: Path) = path.name.endsWith(TEMP_SUFFIX) && path !in activeTemporaryFiles

    @Suppress("SwallowedException") // a file deleted while it is read is not readable
    private fun isReadablePdf(path: Path): Boolean = try {
        val size = fileSystem.metadataOrNull(path)?.size ?: 0L
        size >= PDF_MAGIC.size + PDF_END.size && hasPdfEnds(path, size)
    } catch (e: IOException) {
        false
    }

    private fun hasPdfEnds(path: Path, size: Long): Boolean = fileSystem.source(path).buffer().use { source ->
        val head = source.readByteArray(PDF_MAGIC.size.toLong())
        val tailLength = minOf(TAIL_BYTES, size - PDF_MAGIC.size)
        source.skip(size - PDF_MAGIC.size - tailLength)
        val tail = source.readByteArray(tailLength)
        head.contentEquals(PDF_MAGIC) && tail.contains(PDF_END)
    }

    private fun ByteArray.contains(needle: ByteArray): Boolean =
        (0..size - needle.size).any { start -> needle.indices.all { this[start + it] == needle[it] } }

    companion object {
        /** The suffix of a download that has not been checked and moved into place yet. */
        const val TEMP_SUFFIX = ".download"

        /** How far from the end of a PDF its `%%EOF` marker may be (trailing whitespace, padding). */
        const val TAIL_BYTES = 1024L

        private const val PDFS = "pdfs"
        private const val PDF_EXTENSION = ".pdf"

        /** A versioned copy's name without its extension: `<part>[ alt] (<n>)`. */
        private val VERSIONED = Regex("""(.+) \((\d+)\)""")
        private val PDF_MAGIC = "%PDF-".encodeToByteArray()
        private val PDF_END = "%%EOF".encodeToByteArray()
    }
}
