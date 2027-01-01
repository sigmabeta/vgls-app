package com.vgleadsheets.ui.viewer

import com.vgleadsheets.model.setlist.SetlistEntry
import net.sigmabeta.sage.ui.viewer.DocumentListPlace

/** Whether the reader can open [entry]'s Sheet. An entry whose Song left the catalog can't be read. */
fun isReadable(entry: SetlistEntry): Boolean = !entry.isUnknown

/**
 * A Setlist's [entries] by SAGE's [DocumentListPlace], which keeps where the reader is among them and
 * which were skipped for this reading pass: until the reader is left, not stored. An entry whose Song
 * left the catalog is left out too.
 */
data class SetlistCursor(
    private val entries: List<SetlistEntry>,
    private val place: DocumentListPlace<Long>,
) {
    /** The entry the reader shows, or last showed if it can't open that one any more. */
    val entryId: Long get() = place.entryId

    /** The ids of the entries skipped for this reading pass. */
    val skipped: Set<Long> get() = place.skipped

    /** The entries the reader can open, in running order. */
    val readable: List<SetlistEntry>
        get() {
            val openable = place.openable.toSet()
            return entries.filter { it.id in openable }
        }

    /** The entry shown, or null when it isn't one the reader can open. */
    val current: SetlistEntry? get() = readable.firstOrNull { it.id == entryId }

    /** The same place in the Setlist, now showing [entry]. */
    fun moveTo(entry: SetlistEntry) = copy(place = place.focusOn(entry.id))

    /** The same Setlist, with [entry] left out of the rest of this reading pass. */
    fun skip(entry: SetlistEntry) = copy(place = place.skip(entry.id))

    /** The same place and reading pass, now that the Setlist's entries are [entries]. */
    fun withEntries(entries: List<SetlistEntry>) =
        SetlistCursor(entries, place.withEntries(readableIds(entries)))

    companion object {
        /** The cursor on [entryId] over the Setlist's [entries], keeping only those [isReadable] says. */
        fun over(entries: List<SetlistEntry>, entryId: Long) =
            SetlistCursor(entries, DocumentListPlace(readableIds(entries), entryId))

        private fun readableIds(entries: List<SetlistEntry>) = entries.filter(::isReadable).map { it.id }
    }
}
