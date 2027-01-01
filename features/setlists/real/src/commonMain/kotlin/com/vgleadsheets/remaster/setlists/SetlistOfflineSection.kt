package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.offline.SetlistOfflineStatus
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.CtaListModel
import net.sigmabeta.sage.components.LabelValueListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.NameCaptionListModel
import net.sigmabeta.sage.components.SingleTextListModel
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

/**
 * The Setlist screen's offline section, above the entries: "Not started" and **Download Setlist**
 * while the Setlist is not kept offline, even with no entries yet (kept empty, it has nothing to
 * download, and its upkeep downloads the Songs added later); once it is, its status for playing
 * offline, the count of a download under way on a row of its own, a blocked Setlist's blockers one
 * per row, and what can be done about it: Cancel while waiting or downloading, Resume once paused,
 * and Stop keeping offline. Nothing until the status is known.
 */
fun offlineSection(
    status: SetlistOfflineStatus?,
    entries: List<SetlistEntry>,
    stringProvider: StringProvider,
): List<ListModel> = when (status) {
    null -> emptyList()

    SetlistOfflineStatus.NotKept -> listOf(notStartedRow(stringProvider), downloadCta(stringProvider))

    is SetlistOfflineStatus.Kept -> statusRows(status, entries, stringProvider) +
        keptActions(status, stringProvider)
}

private fun statusRows(
    status: SetlistOfflineStatus.Kept,
    entries: List<SetlistEntry>,
    stringProvider: StringProvider,
): List<ListModel> {
    val readiness = readinessOf(status, entries)
    val statusRow = NameCaptionListModel(
        dataId = STATUS_ROW_ID,
        name = readiness.label(stringProvider),
        caption = statusNote(readiness, status.unknownSongs, stringProvider),
        clickAction = SageAction.Noop,
    )
    return listOf(statusRow) + countRow(readiness, stringProvider) + blockerRows(readiness, stringProvider)
}

/** The count of a download under way, under the status it belongs to. */
private fun countRow(readiness: SetlistReadiness, stringProvider: StringProvider): List<ListModel> {
    val inProgress = readiness as? SetlistReadiness.InProgress ?: return emptyList()
    return listOf(
        LabelValueListModel(
            label = stringProvider.getString(VglsStringId.SETLIST_OFFLINE_DOWNLOADED),
            value = stringProvider.getStringTwoArgs(
                VglsStringId.SETLIST_OFFLINE_PROGRESS,
                inProgress.downloaded.toString(),
                inProgress.required.toString(),
            ),
            clickAction = SageAction.Noop,
            dataId = COUNT_ROW_ID,
        )
    )
}

/** One row for each Song or Unknown entry that blocks the Setlist, under its status. */
private fun blockerRows(readiness: SetlistReadiness, stringProvider: StringProvider): List<ListModel> {
    val blocked = readiness as? SetlistReadiness.Blocked ?: return emptyList()
    return blocked.blockerNames(stringProvider).mapIndexed { index, name ->
        SingleTextListModel(
            name = name,
            clickAction = SageAction.Noop,
            dataId = BLOCKER_ROW_ID_BASE - index,
        )
    }
}

/** The status line of a Setlist nobody keeps offline, above Download Setlist. */
private fun notStartedRow(stringProvider: StringProvider): ListModel = NameCaptionListModel(
    dataId = STATUS_ROW_ID,
    name = SetlistReadiness.NotStarted.label(stringProvider),
    caption = "",
    clickAction = SageAction.Noop,
)

/** The line under the readiness: why an Unknown Song is not downloaded, or that the Setlist is kept. */
private fun statusNote(readiness: SetlistReadiness, unknownSongs: Int, stringProvider: StringProvider): String =
    when {
        unknownSongs == 0 && readiness is SetlistReadiness.Blocked -> ""
        0 == unknownSongs -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_KEPT)
        unknownSongs == 1 -> stringProvider.getString(VglsStringId.SETLIST_OFFLINE_UNKNOWN_SONG)
        else -> stringProvider.getStringOneInt(VglsStringId.SETLIST_OFFLINE_UNKNOWN_SONGS, unknownSongs)
    }

/** Resume whenever Cancel holds it (even once everything is in); Cancel while Sheets are missing. */
internal fun keptActions(status: SetlistOfflineStatus.Kept, stringProvider: StringProvider): List<ListModel> {
    val pauseOrResume = when {
        status.paused -> Triple(Icon.Play, VglsStringId.CTA_SETLIST_DOWNLOAD_RESUME, SetlistOfflineAction.ResumeClicked)

        status.phase in MISSING_SHEETS ->
            Triple(Icon.Pause, VglsStringId.CTA_SETLIST_DOWNLOAD_CANCEL, SetlistOfflineAction.CancelClicked)

        else -> null
    }
    val stop = Triple(Icon.Clear, VglsStringId.CTA_SETLIST_DOWNLOAD_STOP, SetlistOfflineAction.StopKeepingClicked)
    return listOfNotNull(pauseOrResume, stop).map { (icon, label, action) -> cta(icon, label, action, stringProvider) }
}

private fun downloadCta(stringProvider: StringProvider) =
    cta(Icon.OfflineOutline, VglsStringId.CTA_SETLIST_DOWNLOAD, SetlistOfflineAction.DownloadClicked, stringProvider)

private fun cta(icon: Icon, label: VglsStringId, action: SageAction, stringProvider: StringProvider) =
    CtaListModel(icon = icon, name = stringProvider.getString(label), clickAction = action)

private val MISSING_SHEETS = setOf(Phase.WAITING_FOR_CONNECTION, Phase.DOWNLOADING, Phase.INCOMPLETE)

/** Clear of the entries' row ids, which are their positive database ids. */
private const val STATUS_ROW_ID = -1L
private const val COUNT_ROW_ID = -2L
private const val BLOCKER_ROW_ID_BASE = -3L
