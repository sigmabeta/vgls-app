package com.vgleadsheets.ui.viewer

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.SetlistEntry
import net.sigmabeta.sage.ui.pagestrip.TurnDirection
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
    fun theNeighboursAreTheEntriesEitherSide() {
        val cursor = SetlistCursor.over(entries(1, 2, 3), entryId = 20)

        assertEquals(30L, cursor.neighbour(TurnDirection.FORWARD)?.id)
        assertEquals(10L, cursor.neighbour(TurnDirection.BACKWARD)?.id)
    }

    @Test
    fun thereIsNoNeighbourPastEitherEnd() {
        val list = entries(1, 2)

        assertNull(SetlistCursor.over(list, entryId = 10).neighbour(TurnDirection.BACKWARD))
        assertNull(SetlistCursor.over(list, entryId = 20).neighbour(TurnDirection.FORWARD))
    }

    @Test
    fun entriesWhoseSongLeftTheCatalogAreSkippedBothWays() {
        val cursor = SetlistCursor.over(entries(1, null, 3, null), entryId = 30)

        assertEquals(10L, cursor.neighbour(TurnDirection.BACKWARD)?.id)
        assertNull(cursor.neighbour(TurnDirection.FORWARD))
        assertEquals(30L, SetlistCursor.over(entries(1, null, 3), entryId = 10).neighbour(TurnDirection.FORWARD)?.id)
    }

    @Test
    fun aRepeatedSongKeepsEachEntrysPlace() {
        val list = entries(1, 2, 1)

        assertEquals(20L, SetlistCursor.over(list, entryId = 10).neighbour(TurnDirection.FORWARD)?.id)
        assertNull(SetlistCursor.over(list, entryId = 30).neighbour(TurnDirection.FORWARD))
    }

    @Test
    fun movingKeepsTheSetlistAndShowsTheNewEntry() {
        val list = entries(1, 2, 3)
        val moved = SetlistCursor.over(list, entryId = 10).moveTo(list[2])

        assertEquals(30L, moved.current?.id)
        assertEquals(20L, moved.neighbour(TurnDirection.BACKWARD)?.id)
    }

    @Test
    fun anEntrySkippedForThePassIsPassedOverInBothDirections() {
        val list = entries(1, 2, 3)

        val forward = SetlistCursor.over(list, entryId = 10, skipped = setOf(20L))
        val backward = SetlistCursor.over(list, entryId = 30, skipped = setOf(20L))

        assertEquals(30L, forward.neighbour(TurnDirection.FORWARD)?.id)
        assertEquals(10L, backward.neighbour(TurnDirection.BACKWARD)?.id)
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
        assertEquals(10L, skipped.neighbour(TurnDirection.BACKWARD)?.id)
        assertEquals(30L, skipped.neighbour(TurnDirection.FORWARD)?.id)
    }

    @Test
    fun thereIsNoNeighbourWhenEveryOtherEntryIsSkipped() {
        val cursor = SetlistCursor.over(entries(1, 2), entryId = 10, skipped = setOf(20L))

        assertNull(cursor.neighbour(TurnDirection.FORWARD))
        assertNull(cursor.neighbour(TurnDirection.BACKWARD))
    }
}
