package com.vgleadsheets.ui.viewer

import com.vgleadsheets.downloader.sheetPartApiId
import com.vgleadsheets.model.Song
import com.vgleadsheets.strings.VglsStringId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageState
import net.sigmabeta.sage.components.ErrorStateListModel
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.StringProvider

data class ViewerState(
    val song: LCE<Song> = LCE.Uninitialized,
    val partApiId: String? = null,
    /** The 0-based Focused page: the requested Page on opening, then wherever the page strip moves it. */
    val focusedPage: Int = 0,
    val buttonsVisible: Boolean = true,
    val keepScreenOn: Boolean? = null,
    /** When true, the page strip scrolls freely in portrait instead of snapping one page per swipe. */
    val scrollFreelyInPortrait: Boolean = false,
    val isZoomedIn: Boolean = false,
    val isAltSelected: LCE<Boolean> = LCE.Uninitialized,
    val isSongHistoryEntryRecorded: Boolean = false,
    /** Where the reader is in a Setlist, or null for a Sheet opened on its own. */
    val setlist: SetlistCursor? = null,
    /**
     * In a Setlist, whether each Song's alternate is selected, by Song id, for every entry the reader
     * can open; null until they have loaded.
     */
    val alternates: ImmutableMap<Long, Boolean>? = null,
    /**
     * In a Setlist, how many landed updates each entry's Sheet has been opened again for, by entry
     * id: a kept Song's update is swapped in only while its Sheet is off screen.
     */
    val updatesSwappedIn: ImmutableMap<Long, Int> = persistentMapOf(),
) : SageState {
    fun title(stringProvider: StringProvider): TitleBarModel = if (song is LCE.Content) {
            val gameName = song.data.gameName
            TitleBarModel(
                title = song.data.name,
                subtitle = stringProvider.getStringOneArg(VglsStringId.SCREEN_SUBTITLE_SONG_DETAIL, gameName),
            )
        } else {
            TitleBarModel()
        }

    /**
     * The whole Sheet the viewer shows, for the selected part (Part C for a vocal part with no lyric
     * Pages, as the downloaders pick it), or null until the song, the part and the alternate
     * selection have loaded or when it has no Pages.
     */
    fun sheet(): ViewerSheet? {
        if (song !is LCE.Content || partApiId == null || isAltSelected !is LCE.Content) return null
        return song.data.viewerSheet(partApiId, isAltSelected.data).takeIf { it.pageCount > 0 }
    }

    /**
     * In a Setlist, the Sheet of every entry the reader can open, in running order, each resolved by
     * the same rules as [sheet]; null until the part and the alternates have loaded, or outside a
     * Setlist. A Song whose alternate setting hasn't loaded yet (an entry just added) shows its
     * regular Sheet until it has. An entry whose Sheet an update was swapped into has a new config
     * ([updatesSwappedIn]), so the strip opens it again.
     */
    fun setlistSheets(): List<SetlistSheet>? {
        if (setlist == null || partApiId == null || alternates == null) return null
        return setlist.readable.mapNotNull { entry ->
            entry.song?.let { song ->
                val sheet = song.viewerSheet(partApiId, alternates[song.id] ?: false)
                SetlistSheet(entry.id, sheet.reopenedFor(updatesSwappedIn[entry.id] ?: 0))
            }
        }
    }

    fun error(stringProvider: StringProvider): ImmutableList<ErrorStateListModel> = if (song is LCE.Error) {
        persistentListOf(
            ErrorStateListModel(
                failedOperationName = song.operationName,
                errorString = stringProvider.getString(VglsStringId.ERROR_VIEWER_SONG_NOT_FOUND),
                error = song.error
            )
        )
    } else {
        persistentListOf()
    }

    fun shouldShowLyricsWarning(): Boolean = if (song is LCE.Content && partApiId != null) {
            song.data.sheetPartApiId(partApiId) != partApiId
        } else {
            false
        }
}

/**
 * This Sheet with a config that differs once for each of [updates] swapped into it: its
 * `cacheVersion` counts them on from the catalog's, as the document behind it changed each time.
 */
private fun ViewerSheet.reopenedFor(updates: Int): ViewerSheet =
    if (updates == 0) this else copy(config = config.copy(cacheVersion = config.cacheVersion + updates))

/** The Sheet a Setlist entry shows: the Setlist entry [entryId]'s Song, resolved as the reader opens it. */
data class SetlistSheet(val entryId: Long, val sheet: ViewerSheet)

/**
 * This Song's Sheet for the part [partApiId] (Part C for a vocal part with no lyric Pages, as the
 * downloaders pick it) and its alternate if [isAltSelected]. Its Page count is the catalog's, which
 * may be 0.
 */
private fun Song.viewerSheet(partApiId: String, isAltSelected: Boolean): ViewerSheet {
    val actualPartApiId = sheetPartApiId(partApiId)
    return ViewerSheet(
        config = PdfConfigById(
            documentId = id,
            pageNumber = null,
            isAltSelected = isAltSelected,
            pdfSize = PdfSize.FILL,
            cacheVersion = lastModifiedOnServer,
        ),
        partApiId = actualPartApiId,
        title = name,
        gameName = gameName,
        composers = composers?.map { it.name }?.toImmutableList() ?: persistentListOf(),
        pageCount = pageCount(actualPartApiId, isAltSelected),
    )
}

/**
 * One Sheet as the viewer shows it: [config] addresses the whole document (no page number), and
 * [partApiId] is the part it is drawn for, so a change of part opens it again.
 */
data class ViewerSheet(
    val config: PdfConfigById,
    val partApiId: String,
    val title: String,
    val gameName: String,
    val composers: ImmutableList<String>,
    val pageCount: Int,
) {
    /**
     * What a screen reader announces for the 0-based [page], and what the benchmark looks for: in
     * English, "<title> from <game>, page <page + 1>".
     */
    fun pageDescription(page: Int, stringProvider: StringProvider): String = stringProvider.getStringTwoArgs(
        VglsStringId.ACCY_CDESC_VIEWER_PAGE,
        stringProvider.getStringTwoArgs(VglsStringId.ACCY_CDESC_VIEWER_SHEET, title, gameName),
        (page + 1).toString(),
    )
}
