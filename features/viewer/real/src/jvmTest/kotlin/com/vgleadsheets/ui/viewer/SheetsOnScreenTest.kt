package com.vgleadsheets.ui.viewer

import kotlin.test.Test
import kotlin.test.assertEquals

/** Which Setlist entries' Sheets may be on screen, so an update isn't swapped in under the reader. */
class SheetsOnScreenTest {
    @Test
    fun inPortraitTheFocusedEntryAndItsNeighboursCount() {
        val onScreen = entriesMaybeOnScreen(List(6) { 2 }, focusedEntry = 2, focusedPage = 0, pagesInView = 1)

        assertEquals(setOf(1, 2, 3), onScreen)
    }

    @Test
    fun atTheSetlistsStartOnlyTheNextEntryIsANeighbour() {
        val onScreen = entriesMaybeOnScreen(List(4) { 3 }, focusedEntry = 0, focusedPage = 2, pagesInView = 1)

        assertEquals(setOf(0, 1), onScreen)
    }

    @Test
    fun inLandscapeEveryEntryWithinTheViewportsPagesCounts() {
        val onScreen = entriesMaybeOnScreen(List(8) { 1 }, focusedEntry = 4, focusedPage = 0, pagesInView = 3)

        assertEquals(setOf(1, 2, 3, 4, 5, 6, 7), onScreen)
    }

    @Test
    fun inLandscapeTheFocusedSheetsOwnPagesUseUpTheReach() {
        // Focused on the first of four Pages: three more fill the view forward, none of the next entry's.
        val onScreen = entriesMaybeOnScreen(listOf(1, 1, 4, 1, 1), focusedEntry = 2, focusedPage = 0, pagesInView = 3)

        assertEquals(setOf(0, 1, 2, 3), onScreen)
    }

    @Test
    fun aLongNeighbourEndsTheReach() {
        val onScreen = entriesMaybeOnScreen(listOf(1, 5, 1, 1), focusedEntry = 3, focusedPage = 0, pagesInView = 3)

        assertEquals(setOf(1, 2, 3), onScreen)
    }

    @Test
    fun anUnknownFocusCountsEveryEntry() {
        val onScreen = entriesMaybeOnScreen(List(3) { 1 }, focusedEntry = -1, focusedPage = 0, pagesInView = 1)

        assertEquals(setOf(0, 1, 2), onScreen)
    }
}
