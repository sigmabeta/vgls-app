package com.vgleadsheets.analytics.firebase

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.vgleadsheets.analytics.VglsAnalytics
import kotlinx.coroutines.CoroutineScope
import net.sigmabeta.sage.android.analytics.firebase.FirebaseAnalyticsImpl
import net.sigmabeta.sage.coroutines.SageDispatchers

// Constructed explicitly by VglsAnalyticsModule (analytics:di); no @Inject needed here so real stays
// a plain android module with no Metro dependency (real/di split).
class VglsFirebaseAnalyticsImpl(
    firebaseAnalytics: FirebaseAnalytics,
    dispatchers: SageDispatchers,
    coroutineScope: CoroutineScope,
) : FirebaseAnalyticsImpl(firebaseAnalytics, dispatchers, coroutineScope),
    VglsAnalytics {
    override fun logGameView(gameName: String) {
        val details = Bundle()
        details.putString(PARAM_GAME_NAME, gameName)
        logEventInBackground(EVENT_GAME_VIEW, details)
    }

    override fun logComposerView(composerName: String) {
        val details = Bundle()
        details.putString(PARAM_COMPOSER_NAME, composerName)
        logEventInBackground(EVENT_COMPOSER_VIEW, details)
    }

    override fun logSongView(id: Long, songName: String, gameName: String, transposition: String?) {
        val details = Bundle()
        details.putString(PARAM_ID, id.toString())
        details.putString(PARAM_SONG_NAME, songName)
        details.putString(PARAM_GAME_NAME, gameName)
        details.putString(PARAM_SHEET_TITLE, "$gameName|$songName")
        details.putString(PARAM_TRANSPOSITION, transposition)
        logEventInBackground(EVENT_SONG_VIEW, details)
    }

    override fun logRandomSongView(songName: String, gameName: String, transposition: String) {
        val details = Bundle()
        details.putString(PARAM_SONG_NAME, songName)
        details.putString(PARAM_GAME_NAME, gameName)
        details.putString(PARAM_TRANSPOSITION, transposition)
        logEventInBackground(EVENT_RANDOM_VIEW, details)
    }

    override fun logSetlistCreate(withSong: Boolean) {
        val details = Bundle()
        details.putString(PARAM_WITH_SONG, withSong.toString())
        logEventInBackground(EVENT_SETLIST_CREATE, details)
    }

    override fun logSetlistAddSong() = logEventInBackground(EVENT_SETLIST_ADD_SONG)

    override fun logSetlistReorder() = logEventInBackground(EVENT_SETLIST_REORDER)

    override fun logSetlistRemoveEntry() = logEventInBackground(EVENT_SETLIST_REMOVE_ENTRY)

    override fun logSetlistRead() = logEventInBackground(EVENT_SETLIST_READ)

    override fun logSetlistDownload() = logEventInBackground(EVENT_SETLIST_DOWNLOAD)

    override fun logSetlistDownloadCancel() = logEventInBackground(EVENT_SETLIST_DOWNLOAD_CANCEL)

    override fun logSetlistDownloadResume() = logEventInBackground(EVENT_SETLIST_DOWNLOAD_RESUME)

    override fun logSetlistStopKeeping() = logEventInBackground(EVENT_SETLIST_STOP_KEEPING)

    override fun logSetlistSkip() = logEventInBackground(EVENT_SETLIST_SKIP)

    companion object {
        const val EVENT_SONG_VIEW = "song_view"
        const val EVENT_GAME_VIEW = "game_view"
        const val EVENT_COMPOSER_VIEW = "composer_view"
        const val EVENT_RANDOM_VIEW = "song_view_random"
        const val EVENT_SETLIST_CREATE = "setlist_create"
        const val EVENT_SETLIST_ADD_SONG = "setlist_add_song"
        const val EVENT_SETLIST_REORDER = "setlist_reorder"
        const val EVENT_SETLIST_REMOVE_ENTRY = "setlist_remove_entry"
        const val EVENT_SETLIST_READ = "setlist_read"
        const val EVENT_SETLIST_DOWNLOAD = "setlist_download"
        const val EVENT_SETLIST_DOWNLOAD_CANCEL = "setlist_download_cancel"
        const val EVENT_SETLIST_DOWNLOAD_RESUME = "setlist_download_resume"
        const val EVENT_SETLIST_STOP_KEEPING = "setlist_stop_keeping"
        const val EVENT_SETLIST_SKIP = "setlist_skip"

        const val PARAM_GAME_NAME = "game_name"
        const val PARAM_SHEET_TITLE = "sheet_title"
        const val PARAM_ID = "id"
        const val PARAM_SONG_NAME = "song_name"
        const val PARAM_COMPOSER_NAME = "composer_name"
        const val PARAM_TRANSPOSITION = "transposition"
        const val PARAM_WITH_SONG = "with_song"
    }
}
