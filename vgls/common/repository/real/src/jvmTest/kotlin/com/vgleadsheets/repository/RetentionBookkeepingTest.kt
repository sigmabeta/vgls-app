package com.vgleadsheets.repository

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The retention's background-update claims and refresh tracking, which hold only what is current. */
class RetentionBookkeepingTest {
    private val claims = UpdateClaims<String>(BACKOFF_MS)

    @Test
    fun aSheetUpdatingIsNotClaimedAgainUntilItsUpdateFinishes() {
        val first = Any()
        assertTrue(claims.claim(SHEET, first, now = 0))
        assertFalse(claims.claim(SHEET, Any(), now = 0))

        claims.finish(SHEET, first)

        assertTrue(claims.claim(SHEET, Any(), now = 0))
    }

    @Test
    fun anUpdateThatNeverGotTheClaimDoesNotEndAnother() {
        val owner = Any()
        claims.claim(SHEET, owner, now = 0)

        claims.finish(SHEET, Any())

        assertFalse(claims.claim(SHEET, Any(), now = 0))
    }

    @Test
    fun onlyTheUpdateThatClaimedASheetHoldsItAndOnlyUntilItFinishes() {
        val owner = Any()
        claims.claim(SHEET, owner, now = 0)
        assertTrue(claims.holds(SHEET, owner))
        assertFalse(claims.holds(SHEET, Any()))

        claims.finish(SHEET, owner)

        assertFalse(claims.holds(SHEET, owner))
    }

    @Test
    fun aFailedUpdateBacksOffForItsWhileOnly() {
        val owner = Any()
        claims.claim(SHEET, owner, now = 0)
        claims.failed(SHEET, now = 0)
        claims.finish(SHEET, owner)

        assertFalse(claims.claim(SHEET, Any(), now = BACKOFF_MS - 1))
        assertTrue(claims.claim(SHEET, Any(), now = BACKOFF_MS))
    }

    @Test
    fun failuresAreForgottenOnceTheirBackoffIsOver() {
        repeat(MANY) { index ->
            val owner = Any()
            claims.claim("sheet $index", owner, now = 0)
            claims.failed("sheet $index", now = 0)
            claims.finish("sheet $index", owner)
        }
        assertEquals(MANY, claims.size)

        claims.claim(SHEET, Any(), now = BACKOFF_MS)

        assertEquals(1, claims.size, "only the Sheet updating now")
    }

    @Test
    fun aFailureForgetsTheFailuresWhoseBackoffIsOver() {
        repeat(MANY) { index -> claims.failed("sheet $index", now = 0) }

        claims.failed(SHEET, now = BACKOFF_MS)

        assertEquals(1, claims.size, "only the failure still backing off")
    }

    @Test
    fun aRefreshUnderWayOrBegunSinceIsSeen() {
        val refreshes = CatalogRefreshes()
        val before = refreshes.quiet()

        refreshes.begin()
        assertNull(refreshes.quiet())
        assertEquals(1, refreshes.underWay.value)
        refreshes.end()
        assertEquals(0, refreshes.underWay.value)

        assertNotEquals(before, refreshes.quiet())
        assertEquals(refreshes.quiet(), refreshes.quiet())
    }

    private companion object {
        const val SHEET = "Game - Tune/C"
        const val BACKOFF_MS = 60_000L
        const val MANY = 300
    }
}
