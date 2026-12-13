package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.ui.StringProvider

/**
 * What a Setlist's readiness reads on its screen: as in the index ([caption]), except that a blocked
 * Setlist names what blocks it, since the screen has room for the names.
 */
internal fun SetlistReadiness.label(stringProvider: StringProvider): String =
    if (this is SetlistReadiness.Blocked) blockedLabel(stringProvider) else caption(stringProvider)

/**
 * What a Setlist's row in the index reads under its name: one line, the readiness itself, then the
 * progress label of a download still under way, with a count of the blockers rather than their names,
 * since a row has no room for them.
 */
internal fun SetlistReadiness.caption(stringProvider: StringProvider): String = when (this) {
    SetlistReadiness.NotStarted -> stringProvider.getString(VglsStringId.SETLIST_NOT_STARTED)

    SetlistReadiness.Empty -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_NOTHING)

    is SetlistReadiness.InProgress -> phaseLabel(phase, downloaded, required, stringProvider)

    SetlistReadiness.Ready -> stringProvider.getString(VglsStringId.SETLIST_READY)

    is SetlistReadiness.UpdatePending -> stringProvider.getString(VglsStringId.SETLIST_READY_UPDATE_PENDING)

    is SetlistReadiness.Blocked ->
        stringProvider.getStringOneInt(VglsStringId.SETLIST_READY_BLOCKED_COUNT, unknown.size + missing.size)
}

/** "Blocked by:" and what blocks it, Unknown entries by place first, in the strings' list format. */
private fun SetlistReadiness.Blocked.blockedLabel(stringProvider: StringProvider): String {
    val names = unknown.map { stringProvider.getStringOneInt(VglsStringId.SETLIST_READY_UNKNOWN_ENTRY, it) } + missing
    return if (names.isEmpty()) {
        stringProvider.getString(VglsStringId.SETLIST_READY_BLOCKED)
    } else {
        val list = names.reduce { listed, next ->
            stringProvider.getStringTwoArgs(VglsStringId.SETLIST_READY_BLOCKED_LIST, listed, next)
        }
        stringProvider.getStringOneArg(VglsStringId.SETLIST_READY_BLOCKED_BY, list)
    }
}

/**
 * The progress label of a kept Setlist in [phase], [downloaded] of [required] Sheets readable. Once
 * every Sheet is in, or there is nothing to download, it reads as that readiness does.
 */
internal fun phaseLabel(phase: Phase, downloaded: Int, required: Int, stringProvider: StringProvider): String {
    val done = downloaded.toString()
    val of = required.toString()
    return when (phase) {
        Phase.WAITING_FOR_CONNECTION -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_WAITING)
        Phase.DOWNLOADING -> stringProvider.getStringTwoArgs(VglsStringId.SETLIST_OFFLINE_DOWNLOADING, done, of)
        Phase.PAUSED -> stringProvider.getStringTwoArgs(VglsStringId.SETLIST_OFFLINE_PAUSED, done, of)
        Phase.DOWNLOADED -> SetlistReadiness.Ready.caption(stringProvider)
        Phase.INCOMPLETE -> stringProvider.getStringTwoArgs(VglsStringId.SETLIST_OFFLINE_INCOMPLETE, done, of)
        Phase.NOTHING_TO_DOWNLOAD -> SetlistReadiness.Empty.caption(stringProvider)
    }
}
