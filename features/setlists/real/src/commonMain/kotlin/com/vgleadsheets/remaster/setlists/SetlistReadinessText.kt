package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.ui.StringProvider

/**
 * What a Setlist's readiness reads as its status on its screen and in the index: only the status,
 * never a count or a list of blockers. A blocked Setlist shows its blockers as rows of their own
 * on its screen.
 */
internal fun SetlistReadiness.label(stringProvider: StringProvider): String =
    if (this is SetlistReadiness.Blocked) {
        stringProvider.getString(VglsStringId.SETLIST_READY_BLOCKED)
    } else {
        caption(stringProvider)
    }

/**
 * What a Setlist's row in the index reads under its name: one line, the readiness itself, with a
 * count of the blockers rather than their names, since a row has no room for them.
 */
internal fun SetlistReadiness.caption(stringProvider: StringProvider): String = when (this) {
    SetlistReadiness.NotStarted -> stringProvider.getString(VglsStringId.SETLIST_NOT_STARTED)

    SetlistReadiness.Empty -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_NOTHING)

    is SetlistReadiness.InProgress -> phaseLabel(phase, stringProvider)

    SetlistReadiness.Ready -> stringProvider.getString(VglsStringId.SETLIST_READY)

    is SetlistReadiness.UpdatePending -> stringProvider.getString(VglsStringId.SETLIST_READY_UPDATE_PENDING)

    is SetlistReadiness.Blocked ->
        stringProvider.getStringOneInt(VglsStringId.SETLIST_READY_BLOCKED_COUNT, unknown.size + missing.size)
}

/** What blocks this Setlist, Unknown entries by place first, one name per blocker row. */
internal fun SetlistReadiness.Blocked.blockerNames(stringProvider: StringProvider): List<String> =
    unknown.map { stringProvider.getStringOneInt(VglsStringId.SETLIST_READY_UNKNOWN_ENTRY, it) } + missing

/**
 * The status label of a kept Setlist in [phase], without a count. Once every Sheet is in, or there
 * is nothing to download, it reads as that readiness does.
 */
internal fun phaseLabel(phase: Phase, stringProvider: StringProvider): String = when (phase) {
    Phase.WAITING_FOR_CONNECTION -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_WAITING)
    Phase.DOWNLOADING -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_DOWNLOADING)
    Phase.PAUSED -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_PAUSED)
    Phase.DOWNLOADED -> SetlistReadiness.Ready.caption(stringProvider)
    Phase.INCOMPLETE -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_INCOMPLETE)
    Phase.NOTHING_TO_DOWNLOAD -> SetlistReadiness.Empty.caption(stringProvider)
}
