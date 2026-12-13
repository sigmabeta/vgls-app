package com.vgleadsheets.uitest

/** What the Setlist screen's offline section reads and offers. */
internal object SetlistDownloadText {
    const val DOWNLOAD = "Download Setlist"
    const val CANCEL = "Cancel download"
    const val RESUME = "Resume download"
    const val STOP = "Stop keeping offline"
    const val WAITING = "Waiting for connection"
    const val NOTHING = "Nothing to download"
    const val READY = "Ready"
    const val NOT_STARTED = "Not started"
    const val UPDATE_PENDING = "Available offline · update pending"

    fun downloading(done: Int, of: Int) = "Downloading $done of $of"
    fun paused(done: Int, of: Int) = "Paused · $done of $of downloaded"
    fun blockedBy(vararg names: String) = "Blocked by: " + names.joinToString(", ")
    fun blockedCount(count: Int) = "Blocked ($count)"
    fun unknownEntry(place: Int) = "Unknown Song (entry $place)"
    fun unknownSkipped(count: Int) = if (count == 1) "1 unknown Song skipped" else "$count unknown Songs skipped"
}
