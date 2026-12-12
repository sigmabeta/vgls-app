package com.vgleadsheets.uitest

/** What the Setlist screen's offline section reads and offers. */
internal object SetlistDownloadText {
    const val DOWNLOAD = "Download Setlist"
    const val CANCEL = "Cancel download"
    const val RESUME = "Resume download"
    const val STOP = "Stop keeping offline"
    const val WAITING = "Waiting for connection"
    const val DOWNLOADED = "Downloaded"
    const val NOTHING = "Nothing to download"

    fun downloading(done: Int, of: Int) = "Downloading $done of $of"
    fun paused(done: Int, of: Int) = "Paused · $done of $of downloaded"
    fun incomplete(done: Int, of: Int) = "Downloaded $done of $of · some Sheets failed"
    fun unknownSkipped(count: Int) = if (count == 1) "1 unknown Song skipped" else "$count unknown Songs skipped"
}
