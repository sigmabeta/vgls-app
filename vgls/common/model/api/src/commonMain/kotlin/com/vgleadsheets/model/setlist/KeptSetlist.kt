package com.vgleadsheets.model.setlist

import com.vgleadsheets.model.Song

/**
 * A Setlist the musician keeps available offline, as stored: whether Cancel has [paused] it, and the
 * catalog Song id of each of its entries, in running order (repeats included).
 */
data class SetlistUpkeep(
    val setlistId: Long,
    val paused: Boolean,
    val songIds: List<Long>,
)

/**
 * A Setlist kept available offline, with its entries' Songs resolved against the catalog: [songs]
 * are the distinct Songs the catalog has, [unknownSongIds] the entries' ids it no longer has.
 */
data class KeptSetlist(
    val setlistId: Long,
    val paused: Boolean,
    val songs: List<Song>,
    val unknownSongIds: Set<Long>,
)
