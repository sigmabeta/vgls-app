package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.ui.StringProvider

/**
 * What a Setlist's readiness reads on its screen: the readiness itself, then the progress label of a
 * download still under way, which is all there is to say about it.
 */
internal fun SetlistReadiness.label(stringProvider: StringProvider): String = when (this) {
    SetlistReadiness.NotStarted -> stringProvider.getString(VglsStringId.SETLIST_NOT_STARTED)
    SetlistReadiness.Empty -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_NOTHING)
    is SetlistReadiness.InProgress -> phaseLabel(phase, done, of, stringProvider)
    SetlistReadiness.Ready -> stringProvider.getString(VglsStringId.SETLIST_READY)
    is SetlistReadiness.UpdatePending -> stringProvider.getString(VglsStringId.SETLIST_READY_UPDATE_PENDING)
    is SetlistReadiness.Blocked -> blockedLabel(stringProvider)
}

/**
 * What a Setlist's row in the index reads under its name: one line, with a count rather than names,
 * since a row has no room for them.
 */
internal fun SetlistReadiness.caption(stringProvider: StringProvider): String = when (this) {
    SetlistReadiness.NotStarted -> stringProvider.getString(VglsStringId.SETLIST_NOT_STARTED)

    SetlistReadiness.Empty -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_NOTHING)

    is SetlistReadiness.InProgress -> phaseLabel(phase, done, of, stringProvider)

    SetlistReadiness.Ready -> stringProvider.getString(VglsStringId.SETLIST_READY)

    is SetlistReadiness.UpdatePending -> stringProvider.getString(VglsStringId.SETLIST_READY_UPDATE_PENDING)

    is SetlistReadiness.Blocked ->
        stringProvider.getStringOneInt(VglsStringId.SETLIST_READY_BLOCKED_COUNT, unknown.size + missing.size)
}

private fun SetlistReadiness.Blocked.blockedLabel(stringProvider: StringProvider): String {
    val names = unknown.map { stringProvider.getStringOneInt(VglsStringId.SETLIST_READY_UNKNOWN_ENTRY, it) } + missing
    return if (names.isEmpty()) {
        stringProvider.getString(VglsStringId.SETLIST_READY_BLOCKED)
    } else {
        stringProvider.getStringOneArg(VglsStringId.SETLIST_READY_BLOCKED_BY, names.joinToString(", "))
    }
}

private fun phaseLabel(phase: Phase, done: Int, of: Int, stringProvider: StringProvider): String {
    val downloaded = done.toString()
    val required = of.toString()
    return when (phase) {
        Phase.WAITING_FOR_CONNECTION -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_WAITING)

        Phase.DOWNLOADING ->
            stringProvider.getStringTwoArgs(VglsStringId.SETLIST_OFFLINE_DOWNLOADING, downloaded, required)

        Phase.PAUSED -> stringProvider.getStringTwoArgs(VglsStringId.SETLIST_OFFLINE_PAUSED, downloaded, required)

        Phase.DOWNLOADED -> stringProvider.getString(VglsStringId.SETLIST_READY)

        Phase.INCOMPLETE ->
            stringProvider.getStringTwoArgs(VglsStringId.SETLIST_OFFLINE_INCOMPLETE, downloaded, required)

        Phase.NOTHING_TO_DOWNLOAD -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_NOTHING)
    }
}
