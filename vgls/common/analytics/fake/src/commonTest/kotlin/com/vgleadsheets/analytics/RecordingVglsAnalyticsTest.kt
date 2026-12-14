package com.vgleadsheets.analytics

import com.vgleadsheets.analytics.RecordingVglsAnalytics.CustomEvent
import net.sigmabeta.sage.analytics.AnalyticsScreenId
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class RecordingVglsAnalyticsTest {
    @Test
    fun `every custom call is recorded in order`() {
        val analytics = RecordingVglsAnalytics()

        analytics.logGameView("Quest")
        analytics.logComposerView("Composer")
        analytics.logSongView(id = 7L, songName = "Theme", gameName = "Quest", transposition = "C")
        analytics.logRandomSongView(songName = "Theme", gameName = "Quest", transposition = "B")
        analytics.logSetlistCreate(withSong = true)
        analytics.logSetlistAddSong()
        analytics.logSetlistReorder()
        analytics.logSetlistRemoveEntry()
        analytics.logSetlistRead()
        analytics.logSetlistDownload()
        analytics.logSetlistDownloadCancel()
        analytics.logSetlistDownloadResume()
        analytics.logSetlistStopKeeping()
        analytics.logSetlistSkip()

        assertEquals(
            listOf(
                CustomEvent.GameView("Quest"),
                CustomEvent.ComposerView("Composer"),
                CustomEvent.SongView(7L, "Theme", "Quest", "C"),
                CustomEvent.RandomSongView("Theme", "Quest", "B"),
                CustomEvent.SetlistCreate(withSong = true),
                CustomEvent.SetlistAddSong,
                CustomEvent.SetlistReorder,
                CustomEvent.SetlistRemoveEntry,
                CustomEvent.SetlistRead,
                CustomEvent.SetlistDownload,
                CustomEvent.SetlistDownloadCancel,
                CustomEvent.SetlistDownloadResume,
                CustomEvent.SetlistStopKeeping,
                CustomEvent.SetlistSkip,
            ),
            analytics.customEvents,
        )
    }

    @Test
    fun `base analytics calls are recorded too`() {
        val analytics = RecordingVglsAnalytics()
        val failure = IllegalStateException("storage")
        val action = SageAction.Noop
        val event = SageEvent.ShowUiChrome

        analytics.logScreenView(action, VglsAnalyticsScreen.HOME)
        analytics.logAction(action, VglsAnalyticsScreen.LIST_SETLIST)
        analytics.logEvent(event)
        analytics.logAutoRefresh()
        analytics.logError("load", "failed", failure)

        val expectedScreenViews: List<Pair<SageAction, AnalyticsScreenId>> =
            listOf(action to VglsAnalyticsScreen.HOME)
        val expectedActions: List<Pair<SageAction, AnalyticsScreenId>> =
            listOf(action to VglsAnalyticsScreen.LIST_SETLIST)
        val expectedEvents = listOf<SageEvent>(event)
        assertEquals(expectedScreenViews, analytics.screenViews.toList())
        assertEquals(expectedActions, analytics.actions.toList())
        assertEquals(expectedEvents, analytics.events.toList())
        assertEquals(1, analytics.autoRefreshCount)
        assertEquals(1, analytics.errors.size)
        assertSame(failure, analytics.errors.single().error)
    }
}
