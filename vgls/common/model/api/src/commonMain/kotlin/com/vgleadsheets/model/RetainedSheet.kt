package com.vgleadsheets.model

/**
 * The last copy of a kept Song's Sheet that was downloaded and found readable: Song [songId]'s Sheet
 * for one part ([partApiId], plain or [isAlternate]), stored under [fileName], verified at
 * [verifiedAt] (epoch millis). It names the file even after a catalog refresh renames the Song's
 * Sheets, so the copy can still be found and read until its replacement is ready. [outdated] once a
 * refresh has changed the Song since: the copy is still readable, but a newer version is wanted.
 */
data class RetainedSheet(
    val songId: Long,
    val partApiId: String,
    val isAlternate: Boolean,
    val fileName: String,
    val verifiedAt: Long,
    val outdated: Boolean,
)
