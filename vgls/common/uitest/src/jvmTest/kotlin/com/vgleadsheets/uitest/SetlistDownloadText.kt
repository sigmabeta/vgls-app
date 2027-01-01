package com.vgleadsheets.uitest

/** What the Setlist screen's offline section reads and offers. */
internal object SetlistDownloadText {
    const val DOWNLOAD = "Download Setlist"
    const val CANCEL = "Cancel download"
    const val RESUME = "Resume download"
    const val STOP = "Stop keeping offline"
    const val WAITING = "Waiting for connection"
    const val DOWNLOADING = "Downloading"
    const val PAUSED = "Paused"
    const val NOTHING = "Nothing to download"
    const val READY = "Ready"
    const val NOT_STARTED = "Not started"
    const val BLOCKED = "Blocked"
    const val DOWNLOADED = "Downloaded"
    const val UPDATE_PENDING = "Update pending"

    fun progress(done: Int, of: Int) = "$done of $of"
    fun unknownEntry(place: Int) = "Unknown Song (entry $place)"
    fun unknownSkipped(count: Int) = if (count == 1) "1 unknown Song skipped" else "$count unknown Songs skipped"
}
