package com.vgleadsheets.ui.viewer

import com.vgleadsheets.model.setlist.SetlistEntry
import net.sigmabeta.sage.ui.pagestrip.TurnDirection

/** Whether the reader can open [entry]'s Sheet. An entry whose Song left the catalog can't be read. */
fun isReadable(entry: SetlistEntry): Boolean = !entry.isUnknown

/** The other way through the Setlist. */
fun TurnDirection.opposite(): TurnDirection = when (this) {
    TurnDirection.FORWARD -> TurnDirection.BACKWARD
    TurnDirection.BACKWARD -> TurnDirection.FORWARD
}

/**
 * Where the reader is in a Setlist: [entryId], the entry it shows, among the entries it can open, in
 * running order. An entry whose Song left the catalog, and one [skipped] for this reading pass, are
 * left out: a Turn past either end of the shown entry's Sheet goes to its [neighbour]; there is none
 * past the Setlist's first or last readable entry.
 */
data class SetlistCursor(
    private val entries: List<SetlistEntry>,
    val entryId: Long,
    /** Entry ids skipped for this reading pass: unreadable until the reader is left, not stored. */
    val skipped: Set<Long> = emptySet(),
) {
    /** The entries the reader can open, in running order. */
    val readable: List<SetlistEntry>
        get() = entries.filter { isReadable(it) && it.id !in skipped }

    /** The entry shown, or null when it isn't one the reader can open. */
    val current: SetlistEntry? get() = readable.firstOrNull { it.id == entryId }

    /** The readable entry next to the shown one in [direction], skipping those it can't open. */
    fun neighbour(direction: TurnDirection): SetlistEntry? {
        val index = entries.indexOfFirst { it.id == entryId }
        if (index < 0) return null
        val step = if (direction == TurnDirection.FORWARD) 1 else -1
        var target = index + step
        while (target in entries.indices) {
            val candidate = entries[target]
            if (isReadable(candidate) && candidate.id !in skipped) return candidate
            target += step
        }
        return null
    }

    /** The same place in the Setlist, now showing [entry]. */
    fun moveTo(entry: SetlistEntry) = copy(entryId = entry.id)

    /** The same Setlist, with [entry] left out of the rest of this reading pass. */
    fun skip(entry: SetlistEntry) = copy(skipped = skipped + entry.id)

    companion object {
        /** The cursor on [entryId] over the Setlist's [entries], keeping only those [isReadable] says. */
        fun over(
            entries: List<SetlistEntry>,
            entryId: Long,
            skipped: Set<Long> = emptySet(),
        ) = SetlistCursor(entries, entryId, skipped)
    }
}
