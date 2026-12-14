package com.vgleadsheets.analytics

import net.sigmabeta.sage.analytics.Analytics

interface VglsAnalytics : Analytics {
    fun logGameView(gameName: String)

    fun logComposerView(composerName: String)

    @Suppress("LongParameterList")
    fun logSongView(
        id: Long,
        songName: String,
        gameName: String,
        transposition: String?,
    )

    fun logRandomSongView(songName: String, gameName: String, transposition: String)

    /** A Setlist was created; [withSong] is true when its first Song was added in the same step. */
    fun logSetlistCreate(withSong: Boolean)

    /** A Song was added to an existing Setlist, or to a Setlist created with it. */
    fun logSetlistAddSong()

    /** Setlist entries were reordered. */
    fun logSetlistReorder()

    /** An entry was removed from a Setlist. */
    fun logSetlistRemoveEntry()

    /** A Sheet was opened from a Setlist. */
    fun logSetlistRead()

    /** Download Setlist: keep the Setlist offline. */
    fun logSetlistDownload()

    /** Cancel a Setlist's download. */
    fun logSetlistDownloadCancel()

    /** Resume a cancelled Setlist download. */
    fun logSetlistDownloadResume()

    /** Stop keeping a Setlist offline. */
    fun logSetlistStopKeeping()

    /** A failed Sheet was skipped in the Setlist reader. */
    fun logSetlistSkip()
}
