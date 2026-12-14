package com.vgleadsheets.downloader

import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song

/**
 * One file in the shared PDF store: a Song's Sheet for one part, plain or alternate. Two equal values
 * are the same file on disk, so a set of them never downloads or counts one file twice.
 */
data class SheetFile(
    val fileName: String,
    val partApiId: String,
    val isAlternate: Boolean,
)

/** One part of a Song, plain or alternate. */
data class SheetVariant(
    val part: Part,
    val isAlternate: Boolean,
)

/**
 * Every part and alternate a Song is kept offline with: each part (Vocals only when the Song has
 * vocals), plain and, when the Song has alternate Pages, alternate.
 */
fun Song.offlineVariants(): List<SheetVariant> {
    val parts = if (hasVocals) Part.entries else Part.entries.minus(Part.VOCAL)
    val alternates = if (altPageCount > 0) listOf(true, false) else listOf(false)
    return parts.flatMap { part -> alternates.map { SheetVariant(part, it) } }
}

/** The store files for [offlineVariants]. */
fun Song.offlineSheetFiles(): List<SheetFile> = offlineSheetFiles(filename, hasVocals, altPageCount)

/** The store files for a Song with this [fileName], [hasVocals] and [altPageCount]. */
fun offlineSheetFiles(fileName: String, hasVocals: Boolean, altPageCount: Int): List<SheetFile> {
    val parts = if (hasVocals) Part.entries else Part.entries.minus(Part.VOCAL)
    val alternates = if (altPageCount > 0) listOf(true, false) else listOf(false)
    return parts.flatMap { part ->
        alternates.map { isAlternate -> SheetFile(fileName, part.apiId, isAlternate) }
    }
}
