package com.vgleadsheets.model.setlist

import com.vgleadsheets.model.Song

/**
 * One occurrence of a Song in a Setlist, at [position] in its running order. The same Song can have
 * many entries, each with its own [id] and place in the sequence.
 *
 * [song] is the resolved catalog Song, or null once the catalog no longer has it. Reading an entry
 * never fails for a missing Song; a null [song] is the marked "Unknown Song" case.
 */
data class SetlistEntry(
    val id: Long,
    val songId: Long,
    val position: Int,
    val song: Song? = null,
) {
    /** True once the catalog no longer has the entry's Song: the list shows Unknown Song, the reader omits it. */
    val isUnknown: Boolean get() = song == null
}
