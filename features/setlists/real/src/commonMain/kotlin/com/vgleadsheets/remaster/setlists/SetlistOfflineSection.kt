package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.offline.SetlistOfflineStatus
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.CtaListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.NameCaptionListModel
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

/**
 * The Setlist screen's offline section, above the entries: **Download Setlist** while the Setlist is
 * not kept offline (and has entries); once it is, where its download stands and what can be done
 * about it: Cancel while waiting or downloading, Resume once paused, and Stop keeping offline.
 * Nothing until the status is known.
 */
fun offlineSection(
    status: SetlistOfflineStatus?,
    hasEntries: Boolean,
    stringProvider: StringProvider,
): List<ListModel> = when (status) {
    null -> emptyList()

    SetlistOfflineStatus.NotKept -> if (hasEntries) {
        val download = SetlistOfflineAction.DownloadClicked
        listOf(cta(Icon.OfflineOutline, VglsStringId.CTA_SETLIST_DOWNLOAD, download, stringProvider))
    } else {
        emptyList()
    }

    is SetlistOfflineStatus.Kept ->
        listOf(statusRow(status, stringProvider)) + keptActions(status, stringProvider)
}

private fun statusRow(status: SetlistOfflineStatus.Kept, stringProvider: StringProvider): ListModel {
    val done = status.downloaded.toString()
    val of = status.required.toString()
    val label = when (status.phase) {
        Phase.WAITING_FOR_CONNECTION -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_WAITING)
        Phase.DOWNLOADING -> stringProvider.getStringTwoArgs(VglsStringId.SETLIST_OFFLINE_DOWNLOADING, done, of)
        Phase.PAUSED -> stringProvider.getStringTwoArgs(VglsStringId.SETLIST_OFFLINE_PAUSED, done, of)
        Phase.DOWNLOADED -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_DOWNLOADED)
        Phase.INCOMPLETE -> stringProvider.getStringTwoArgs(VglsStringId.SETLIST_OFFLINE_INCOMPLETE, done, of)
        Phase.NOTHING_TO_DOWNLOAD -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_NOTHING)
    }
    val caption = when (status.unknownSongs) {
        0 -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_KEPT)
        1 -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_UNKNOWN_SONG)
        else -> stringProvider.getStringOneInt(VglsStringId.SETLIST_OFFLINE_UNKNOWN_SONGS, status.unknownSongs)
    }
    return NameCaptionListModel(
        dataId = STATUS_ROW_ID,
        name = label,
        caption = caption,
        clickAction = SageAction.Noop,
    )
}

/** Resume whenever Cancel holds it (even once everything is in); Cancel while Sheets are missing. */
private fun keptActions(status: SetlistOfflineStatus.Kept, stringProvider: StringProvider): List<ListModel> {
    val pauseOrResume = when {
        status.paused -> Triple(Icon.Play, VglsStringId.CTA_SETLIST_DOWNLOAD_RESUME, SetlistOfflineAction.ResumeClicked)

        status.phase in MISSING_SHEETS ->
            Triple(Icon.Pause, VglsStringId.CTA_SETLIST_DOWNLOAD_CANCEL, SetlistOfflineAction.CancelClicked)

        else -> null
    }
    val stop = Triple(Icon.Clear, VglsStringId.CTA_SETLIST_DOWNLOAD_STOP, SetlistOfflineAction.StopKeepingClicked)
    return listOfNotNull(pauseOrResume, stop).map { (icon, label, action) -> cta(icon, label, action, stringProvider) }
}

private fun cta(icon: Icon, label: VglsStringId, action: SageAction, stringProvider: StringProvider) =
    CtaListModel(icon = icon, name = stringProvider.getString(label), clickAction = action)

private val MISSING_SHEETS = setOf(Phase.WAITING_FOR_CONNECTION, Phase.DOWNLOADING, Phase.INCOMPLETE)

/** Clear of the entries' row ids, which are their positive database ids. */
private const val STATUS_ROW_ID = -1L
