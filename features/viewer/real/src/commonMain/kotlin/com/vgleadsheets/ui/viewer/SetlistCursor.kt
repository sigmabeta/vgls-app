package com.vgleadsheets.ui.viewer

import com.vgleadsheets.model.setlist.SetlistEntry
import net.sigmabeta.sage.ui.pagestrip.TurnDirection

/** Whether the reader can open [entry]'s Sheet. An entry whose Song left the catalog can't be read. */
fun isReadable(entry: SetlistEntry): Boolean = entry.song != null

/**
 * Where the reader is in a Setlist: [entryId], the entry it shows, among [readable], the entries it can
 * open, in running order. A Turn past either end of the entry's Sheet goes to its [neighbour]; there is
 * none past the Setlist's first or last readable entry.
 */
data class SetlistCursor(
    val readable: List<SetlistEntry>,
    val entryId: Long,
) {
    /** The entry shown, or null when it isn't one the reader can open. */
    val current: SetlistEntry? get() = readable.firstOrNull { it.id == entryId }

    /** The readable entry next to the shown one in [direction], or null at that end of the Setlist. */
    fun neighbour(direction: TurnDirection): SetlistEntry? {
        val index = readable.indexOfFirst { it.id == entryId }
        if (index < 0) return null
        val target = if (direction == TurnDirection.FORWARD) index + 1 else index - 1
        return readable.getOrNull(target)
    }

    /** The same place in the Setlist, now showing [entry]. */
    fun moveTo(entry: SetlistEntry) = copy(entryId = entry.id)

    companion object {
        /** The cursor on [entryId] over the Setlist's [entries], keeping only those [isReadable] says. */
        fun over(entries: List<SetlistEntry>, entryId: Long) = SetlistCursor(entries.filter(::isReadable), entryId)
    }
}
