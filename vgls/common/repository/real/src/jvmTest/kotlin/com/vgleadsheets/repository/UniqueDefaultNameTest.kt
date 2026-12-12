package com.vgleadsheets.repository

import kotlin.test.Test
import kotlin.test.assertEquals

class UniqueDefaultNameTest {
    private fun defaultName(number: Int) = "Setlist $number"

    @Test
    fun theFirstSetlistIsNumberOne() {
        assertEquals("Setlist 1", uniqueDefaultName(emptySet(), ::defaultName))
    }

    @Test
    fun theNextNumberFollowsTheTakenOnes() {
        assertEquals("Setlist 3", uniqueDefaultName(setOf("Setlist 1", "Setlist 2"), ::defaultName))
    }

    @Test
    fun aFreedNumberIsReusedBeforeAHigherOne() {
        assertEquals("Setlist 2", uniqueDefaultName(setOf("Setlist 1", "Setlist 3"), ::defaultName))
    }

    @Test
    fun onlyExactDefaultNamesTakeANumber() {
        val existing = setOf("My Setlist 1", "Setlist 1 (encore)", "setlist 1", "Setlist 01")

        assertEquals("Setlist 1", uniqueDefaultName(existing, ::defaultName))
    }
}
