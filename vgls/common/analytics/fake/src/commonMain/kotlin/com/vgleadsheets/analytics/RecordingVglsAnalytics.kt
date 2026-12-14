package com.vgleadsheets.analytics

import net.sigmabeta.sage.analytics.AnalyticsScreenId
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent

/**
 * A [VglsAnalytics] for tests that remembers every call, in order: the base analytics calls and the
 * custom events as typed [CustomEvent]s. It does nothing else.
 */
class RecordingVglsAnalytics : VglsAnalytics {
    /** One custom VGLS analytics event, as the call that logged it. */
    sealed interface CustomEvent {
        data class GameView(val gameName: String) : CustomEvent
        data class ComposerView(val composerName: String) : CustomEvent
        data class SongView(
            val id: Long,
            val songName: String,
            val gameName: String,
            val transposition: String?,
        ) : CustomEvent
        data class RandomSongView(val songName: String, val gameName: String, val transposition: String) : CustomEvent
        data class SetlistCreate(val withSong: Boolean) : CustomEvent
        data object SetlistAddSong : CustomEvent
        data object SetlistReorder : CustomEvent
        data object SetlistRemoveEntry : CustomEvent
        data object SetlistRead : CustomEvent
        data object SetlistDownload : CustomEvent
        data object SetlistDownloadCancel : CustomEvent
        data object SetlistDownloadResume : CustomEvent
        data object SetlistStopKeeping : CustomEvent
        data object SetlistSkip : CustomEvent
    }

    data class LoggedError(val failedOperationName: String, val errorString: String, val error: Throwable)

    val screenViews: MutableList<Pair<SageAction, AnalyticsScreenId>> = mutableListOf()
    val actions: MutableList<Pair<SageAction, AnalyticsScreenId>> = mutableListOf()
    val events: MutableList<SageEvent> = mutableListOf()
    val errors: MutableList<LoggedError> = mutableListOf()
    val customEvents: MutableList<CustomEvent> = mutableListOf()
    var autoRefreshCount: Int = 0
        private set

    override fun logScreenView(action: SageAction, screen: AnalyticsScreenId) {
        screenViews += action to screen
    }

    override fun logAction(action: SageAction, fromScreen: AnalyticsScreenId) {
        actions += action to fromScreen
    }

    override fun logEvent(event: SageEvent) {
        events += event
    }

    override fun logAutoRefresh() {
        autoRefreshCount++
    }

    override fun logError(failedOperationName: String, errorString: String, error: Throwable) {
        errors += LoggedError(failedOperationName, errorString, error)
    }

    override fun logGameView(gameName: String) {
        customEvents += CustomEvent.GameView(gameName)
    }

    override fun logComposerView(composerName: String) {
        customEvents += CustomEvent.ComposerView(composerName)
    }

    override fun logSongView(id: Long, songName: String, gameName: String, transposition: String?) {
        customEvents += CustomEvent.SongView(id, songName, gameName, transposition)
    }

    override fun logRandomSongView(songName: String, gameName: String, transposition: String) {
        customEvents += CustomEvent.RandomSongView(songName, gameName, transposition)
    }

    override fun logSetlistCreate(withSong: Boolean) {
        customEvents += CustomEvent.SetlistCreate(withSong)
    }

    override fun logSetlistAddSong() {
        customEvents += CustomEvent.SetlistAddSong
    }

    override fun logSetlistReorder() {
        customEvents += CustomEvent.SetlistReorder
    }

    override fun logSetlistRemoveEntry() {
        customEvents += CustomEvent.SetlistRemoveEntry
    }

    override fun logSetlistRead() {
        customEvents += CustomEvent.SetlistRead
    }

    override fun logSetlistDownload() {
        customEvents += CustomEvent.SetlistDownload
    }

    override fun logSetlistDownloadCancel() {
        customEvents += CustomEvent.SetlistDownloadCancel
    }

    override fun logSetlistDownloadResume() {
        customEvents += CustomEvent.SetlistDownloadResume
    }

    override fun logSetlistStopKeeping() {
        customEvents += CustomEvent.SetlistStopKeeping
    }

    override fun logSetlistSkip() {
        customEvents += CustomEvent.SetlistSkip
    }
}
