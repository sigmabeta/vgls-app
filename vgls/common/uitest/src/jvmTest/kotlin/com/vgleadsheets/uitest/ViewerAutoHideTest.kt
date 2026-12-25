package com.vgleadsheets.uitest

import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song
import com.vgleadsheets.timers.TimerScale
import com.vgleadsheets.uitest.harness.createTestAppGraph
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Through the real shell, every way of opening the viewer is its own route: the bars auto-hide and
 * the play is recorded, Back before the timer fires leaves the bars shown, and leaving the viewer for
 * another tab stops its timer and a later viewer auto-hides again.
 */
class ViewerAutoHideTest {
    private fun VglsUiTest.twoPageSong(): Song = songWith { it.pageCount(Part.C.apiId, false) == 2 }

    @Test
    fun aLoneSheetAutoHidesTheBarsAndRecordsThePlay() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/0") {
            awaitRoute("songs/viewer/${seed.id}/0")
            val song = songWith { it.id == seed.id }

            awaitViewer(song, page = 0)

            awaitChromeHidden()
            awaitSongPlayRecorded(song)
        }
    }

    @Test
    fun aLoneSheetOpenedOnAnotherPageAutoHidesTheBarsAndRecordsThePlay() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/1") {
            awaitRoute("songs/viewer/${seed.id}/1")
            val song = songWith { it.id == seed.id }

            awaitViewer(song, page = 1)

            awaitChromeHidden()
            awaitSongPlayRecorded(song)
        }
    }

    @Test
    fun aWarmDeepLinkAutoHidesTheBarsAndRecordsThePlay() = runVglsUiTest {
        val song = twoPageSong()
        waitForContent(APP_NAME)

        assertTrue(openLink("vgleadsheets://songs/viewer/${song.id}/1"))
        awaitRoute("songs/viewer/${song.id}/1")
        awaitViewer(song, page = 1)

        awaitChromeHidden()
        awaitSongPlayRecorded(song)
    }

    @Test
    fun aColdDeepLinkAutoHidesTheBarsAndRecordsThePlay() {
        val graph = createTestAppGraph()
        val (game, seed) = runBlocking { graph.vglsApi.getDigest() }
            .games
            .flatMap { game -> game.songs.map { game to it } }
            .first { (_, song) -> song.pageCount >= 2 }

        runVglsUiTest(
            graph = graph,
            launchLink = "vgleadsheets://songs/viewer/${seed.id}/0",
        ) {
            awaitRoute("songs/viewer/${seed.id}/0")
            val song = songWith { it.id == seed.id }

            awaitViewer(song, page = 0)

            awaitChromeHidden()
            awaitSongPlayRecorded(song)
        }
    }

    @Test
    fun aSetlistEntryAutoHidesTheBarsAndRecordsItsPlayAcrossEntries() = runVglsUiTest {
        val (first, second) = distinctSongs(2).map { withPages(it, count = 2) }
        val (setlistId, _) = saveSetlistWithEntries(first, second)

        openSetlist(setlistId)
        readEntry(first)
        awaitChromeHidden()
        awaitSongPlayRecorded(first)

        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(first, page = 1)
        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(second, page = 0)

        awaitChromeHidden()
        awaitSongPlayRecorded(second)
        assertTapShowsTitle(second.name, "from ${second.gameName}")
        awaitViewerSettled()
        awaitChromeHidden()
    }

    @Test
    fun backBeforeTheBarsTimerFiresLeavesTheBarsShown() {
        val graph = createTestAppGraph(timerScale = TimerScale.of(SLOW_TIMER_FACTOR))
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/0") {
            awaitRoute("songs/viewer/${seed.id}/0")
            val song = songWith { it.id == seed.id }
            awaitViewerPageShown(song, page = 0)

            goBack()
            awaitRoute("home")

            runBlocking { delay(PAST_SLOW_TIMER) }
            assertChromeShown()
        }
    }

    @Test
    fun leavingByTabStopsTheTimerAndTheNextViewerAutoHidesAgain() {
        val graph = createTestAppGraph(timerScale = TimerScale.of(SLOW_TIMER_FACTOR))
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/0") {
            awaitRoute("songs/viewer/${seed.id}/0")
            val song = songWith { it.id == seed.id }
            awaitViewerPageShown(song, page = 0)

            clickWhenShown("Browse")
            awaitRoute("browse")
            runBlocking { delay(PAST_SLOW_TIMER) }
            assertChromeShown()

            clickWhenShown("Home")
            awaitRoute("home")
            assertTrue(openLink("vgleadsheets://songs/viewer/${seed.id}/0"))
            awaitRoute("songs/viewer/${seed.id}/0")
            awaitViewer(song, page = 0)

            awaitChromeHidden()
        }
    }

    private companion object {
        const val APP_NAME = "VGLeadSheets"

        /** Makes the viewer's 1.5 s bars timer last [SLOW_TIMER_FACTOR] times as long. */
        const val SLOW_TIMER_FACTOR = 2.0

        /** Longer than the slowed bars timer, so it would have fired by then. */
        val PAST_SLOW_TIMER = (1.5 * SLOW_TIMER_FACTOR).seconds + 0.5.seconds
    }
}
