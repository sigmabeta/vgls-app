package com.vgleadsheets.testing

import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Refuses, as Windows does, to move a file onto or from a path in [open] or to delete one; and every
 * move while [movesFail]. [open] may be changed from any thread.
 */
class OpenFilesFileSystem(delegate: FileSystem) : ForwardingFileSystem(delegate) {
    val open: MutableSet<Path> = ConcurrentHashMap.newKeySet()

    @Volatile
    var movesFail = false

    override fun atomicMove(source: Path, target: Path) {
        if (movesFail || source in open || target in open) throw IOException("$target is open in another process.")
        super.atomicMove(source, target)
    }

    override fun delete(path: Path, mustExist: Boolean) {
        if (path in open) throw IOException("$path is open in another process.")
        super.delete(path, mustExist)
    }
}
