package com.vgleadsheets.offline

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Whether the app's UI is on screen, as the platform tells it. The Setlist upkeep and background
 * Sheet updates work only while it is, so a process started for background work never fetches a
 * kept Setlist's Sheets.
 */
interface AppForegroundSignal {
    val isForeground: Flow<Boolean>
}

/** The signal for an app that is on screen whenever it runs: the desktop app, and the UI specs. */
object AlwaysInForeground : AppForegroundSignal {
    override val isForeground: Flow<Boolean> = flowOf(true)
}
