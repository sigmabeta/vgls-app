package com.vgleadsheets.search

import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.search.SearchViewModel.SearchResults
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.search.SearchSubmission
import net.sigmabeta.sage.testing.FakeTelemetry
import kotlin.test.Test
import kotlin.test.assertEquals

/** When a submission counts as one `search_performed`, and with which number. */
class SearchTelemetryReporterTest {
    private val telemetry = FakeTelemetry()
    private val reporter = SearchTelemetryReporter(telemetry)

    @Test
    fun `two queries that both arrive settled are both recorded`() {
        reporter.onSubmission(settled("abc", games = 2, composers = 1))
        reporter.onSubmission(settled("def", games = 0, composers = 0))

        assertEquals(listOf(3, 0), counts())
    }

    @Test
    fun `the same submission emitted again is not recorded again`() {
        reporter.onSubmission(settled("abc", games = 1))
        reporter.onSubmission(settled("abc", games = 1))

        assertEquals(listOf(1), counts())
    }

    @Test
    fun `nothing is recorded until all three sections have settled`() {
        val none = LCE.Content(emptyList<Nothing>())
        val games = LCE.Content(games(2))
        reporter.onSubmission(SearchSubmission("abc", null))
        reporter.onSubmission(SearchSubmission("abc", SearchResults(none, games, LCE.Loading("composers"))))
        assertEquals(emptyList<Int>(), counts())

        val failed = LCE.Error("composers", IllegalStateException())
        reporter.onSubmission(SearchSubmission("abc", SearchResults(none, games, failed)))
        assertEquals(listOf(2), counts())
    }

    @Test
    fun `the same query is recorded again after the field was cleared`() {
        reporter.onSubmission(settled("abc", games = 1))
        reporter.onSubmission(null)
        reporter.onSubmission(settled("abc", games = 1))

        assertEquals(listOf(1, 1), counts())
    }

    private fun counts() = telemetry.calls.map { (it as FakeTelemetry.Call.Search).resultCount }

    private fun settled(query: String, games: Int = 0, composers: Int = 0) = SearchSubmission(
        query,
        SearchResults(LCE.Content(emptyList()), LCE.Content(games(games)), LCE.Content(composers(composers))),
    )

    private fun games(count: Int): List<Game> = List(count) {
        Game(
            id = it.toLong(),
            name = "Name",
            songs = null,
            hasVocalSongs = false,
            songCount = 1,
            photoUrl = null,
            sheetsPlayed = 0,
            isFavorite = false,
            isAvailableOffline = false,
        )
    }

    private fun composers(count: Int): List<Composer> = List(count) {
        Composer(
            id = it.toLong(),
            name = "Name",
            songs = null,
            songCount = 1,
            photoUrl = null,
            hasVocalSongs = false,
            sheetsPlayed = 0,
            isFavorite = false,
            isAvailableOffline = false,
        )
    }
}
