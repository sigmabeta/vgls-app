package com.vgleadsheets.ui.viewer

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.SetlistEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SetlistCursorTest {
    private fun song(id: Long) = Song(
        id = id,
        name = "Song $id",
        filename = "Game - Song $id",
        gameId = 2L,
        gameName = "Game",
        game = null,
        hasVocals = false,
        pageCount = 2,
        altPageCount = 0,
        lyricPageCount = 0,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0L,
        lastDownloaded = 0L,
    )

    /** Entry ids 10, 20, 30, …, in running order; a null Song id is an entry whose Song left the catalog. */
    private fun entries(vararg songIds: Long?) = songIds.mapIndexed { index, songId ->
        SetlistEntry(id = (index + 1) * 10L, songId = songId ?: 99L, position = index, song = songId?.let(::song))
    }

    @Test
    fun theReadableEntriesAreTheSetlistInRunningOrder() {
        val cursor = SetlistCursor.over(entries(1, 2, 3), entryId = 20)

        assertEquals(listOf(10L, 20L, 30L), cursor.readable.map { it.id })
        assertEquals(20L, cursor.current?.id)
    }

    @Test
    fun entriesWhoseSongLeftTheCatalogAreLeftOut() {
        val cursor = SetlistCursor.over(entries(1, null, 3, null), entryId = 30)

        assertEquals(listOf(10L, 30L), cursor.readable.map { it.id })
        assertNull(SetlistCursor.over(entries(1, null, 3), entryId = 20).current)
    }

    @Test
    fun aRepeatedSongKeepsEachEntrysPlace() {
        val list = entries(1, 2, 1)

        assertEquals(listOf(10L, 20L, 30L), SetlistCursor.over(list, entryId = 10).readable.map { it.id })
        assertEquals(30L, SetlistCursor.over(list, entryId = 30).current?.id)
    }

    @Test
    fun movingKeepsTheSetlistAndShowsTheNewEntry() {
        val list = entries(1, 2, 3)
        val moved = SetlistCursor.over(list, entryId = 10).moveTo(list[2])

        assertEquals(30L, moved.current?.id)
        assertEquals(listOf(10L, 20L, 30L), moved.readable.map { it.id })
    }

    @Test
    fun aSkippedEntryIsNotShownAndLeavesTheRunningOrderForThatPass() {
        val cursor = SetlistCursor.over(entries(1, 2, 3), entryId = 20, skipped = setOf(20L))

        assertNull(cursor.current)
        assertEquals(listOf(10L, 30L), cursor.readable.map { it.id })
    }

    @Test
    fun skippingTheShownEntryKeepsItInTheSetlistButOutOfThePass() {
        val cursor = SetlistCursor.over(entries(1, 2, 3), entryId = 20)

        val skipped = cursor.skip(checkNotNull(cursor.current))

        assertNull(skipped.current)
        assertEquals(listOf(10L, 30L), skipped.readable.map { it.id })
        assertEquals(listOf(10L, 20L, 30L), cursor.readable.map { it.id })
    }

    @Test
    fun onlyTheShownEntryIsLeftWhenEveryOtherEntryIsSkipped() {
        val cursor = SetlistCursor.over(entries(1, 2), entryId = 10, skipped = setOf(20L))

        assertEquals(listOf(10L), cursor.readable.map { it.id })
    }
}
