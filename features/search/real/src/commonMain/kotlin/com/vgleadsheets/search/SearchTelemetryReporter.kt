package com.vgleadsheets.search

import com.vgleadsheets.search.SearchViewModel.SearchResults
import com.vgleadsheets.telemetry.VglsTelemetryScreen
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.search.SearchSubmission
import net.sigmabeta.sage.search.allSettled
import net.sigmabeta.sage.telemetry.Telemetry

/**
 * Records one `search_performed` per submitted query, once all three sections have settled: how many results there
 * were, zero included, and never the query.
 *
 * It is keyed on the submission, not on the pipeline's emission without results that starts one: a `StateFlow`
 * may conflate that one away, so a new query can arrive already settled. The query is only compared here.
 */
internal class SearchTelemetryReporter(private val telemetry: Telemetry) {
    /** The query whose results were recorded; null when no submission is live. */
    private var recordedQuery: String? = null

    fun onSubmission(submission: SearchSubmission<SearchResults>?) {
        val results = submission?.results
        if (submission == null || results == null) {
            // Nothing on screen, or a new submission is starting: the next settled results count.
            recordedQuery = null
            return
        }
        if (submission.query == recordedQuery || !allSettled(results.songs, results.games, results.composers)) return
        recordedQuery = submission.query
        telemetry.recordSearch(
            resultCount = results.songs.resultCount() + results.games.resultCount() + results.composers.resultCount(),
            destination = VglsTelemetryScreen.Search,
        )
    }

    /** A section that failed has none. */
    private fun LCE<List<*>>.resultCount(): Int = (this as? LCE.Content)?.data?.size ?: 0
}
