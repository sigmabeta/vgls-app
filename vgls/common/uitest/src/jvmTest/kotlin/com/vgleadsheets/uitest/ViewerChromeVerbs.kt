@file:OptIn(ExperimentalTestApi::class)

package com.vgleadsheets.uitest

import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import com.vgleadsheets.model.Song
import com.vgleadsheets.nav.SystemUiVisibility
import com.vgleadsheets.network.model.ApiSong
import com.vgleadsheets.timers.TimerScale
import com.vgleadsheets.uitest.harness.TestAppGraph
import com.vgleadsheets.uitest.harness.createTestAppGraph
import com.vgleadsheets.uitest.harness.harnessTimerScale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals

/**
 * Runs [block] on the viewer opened straight from an app link to the fake catalogue's first two-Page
 * Song on 0-based [page]. It waits for the route, resolves the Song, and unless [awaitSheet] is false
 * waits for the Sheet to show [landsOn], which is [page] unless the link points past it. A spec that
 * checks a failed Sheet, or waits only for the Page, sets [awaitSheet] to false. [setUp] runs on the
 * graph before the shell opens and gets the linked fake Song; [timerScale] sizes the graph's timers.
 */
fun runLaunchedViewerTest(
    page: Int,
    landsOn: Int = page,
    timerScale: TimerScale = harnessTimerScale(),
    setUp: TestAppGraph.(seed: ApiSong) -> Unit = {},
    awaitSheet: Boolean = true,
    block: VglsUiTest.(song: Song) -> Unit,
) {
    val graph = createTestAppGraph(timerScale = timerScale)
    val seed = graph.fakeSongs().first { it.pageCount == 2 }
    val route = "songs/viewer/${seed.id}/$page"
    runVglsUiTest(
        graph = graph,
        setUp = { setUp(seed) },
        launchLink = "vgleadsheets://$route",
    ) {
        awaitRoute(route)
        val song = songWith { it.id == seed.id }
        if (awaitSheet) awaitViewer(song, landsOn)
        block(song)
    }
}

/** Waits until [song]'s 0-based [page] shows, without waiting for the app bars to hide. */
fun VglsUiTest.awaitViewerPageShown(song: Song, page: Int) {
    val description = pageDescription(song, page)
    try {
        ui.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            ui.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
    } catch (timeout: ComposeTimeoutException) {
        throw AssertionError("Timed out waiting until page ${page + 1} shows", timeout)
    }
}

/** Waits until the shell reports the app bars hidden. */
fun VglsUiTest.awaitChromeHidden() {
    try {
        ui.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            navViewModel?.uiState?.value?.visibility == SystemUiVisibility.HIDDEN
        }
    } catch (timeout: ComposeTimeoutException) {
        val visibility = navViewModel?.uiState?.value?.visibility
        throw AssertionError("Timed out waiting until the app bars hide (visibility: $visibility)", timeout)
    }
}

/** Asserts that the shell's app bars are shown now. */
fun VglsUiTest.assertChromeShown() {
    assertEquals(
        SystemUiVisibility.VISIBLE,
        navViewModel?.uiState?.value?.visibility,
        "The app bars should be shown",
    )
}

/** Waits until [song] is recorded in the app's play history. */
fun VglsUiTest.awaitSongPlayRecorded(song: Song) = awaitSongPlayRecorded(song.id)

/** Waits until the Song with [songId] is recorded in the app's play history. */
fun VglsUiTest.awaitSongPlayRecorded(songId: Long) {
    try {
        ui.waitUntil(timeoutMillis = HISTORY_TIMEOUT_MS) {
            runBlocking { graph.songHistoryRepository.getRecentSongs().first() }
                .any { it.second.id == songId }
        }
    } catch (timeout: ComposeTimeoutException) {
        throw AssertionError("Timed out waiting until Song $songId is recorded in play history", timeout)
    }
}

/** The harness's own load timeout (`waitForContent`). */
private const val LOAD_TIMEOUT_MS = 10_000L

/** How long the viewer's 10 s play-history timer may take before the play is recorded. */
private const val HISTORY_TIMEOUT_MS = 20_000L
