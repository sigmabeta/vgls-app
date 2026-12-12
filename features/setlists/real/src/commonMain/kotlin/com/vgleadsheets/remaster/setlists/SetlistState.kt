package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.offline.SetlistOfflineStatus
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.EmptyStateListModel
import net.sigmabeta.sage.components.ImageNameCaptionListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.list.ColumnType
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

/** One Setlist: its name and its entries, in running order. */
@Suppress("MagicNumber")
data class SetlistState(
    val setlist: LCE<Setlist?> = LCE.Uninitialized,
    val entries: LCE<List<SetlistEntry>> = LCE.Uninitialized,
    /** Download Setlist's status; null until known. */
    val offline: SetlistOfflineStatus? = null,
) : ListState() {
    override val columnType = ColumnType.Regular(160)

    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = (setlist as? LCE.Content)?.data?.name
    )

    override fun toListItems(stringProvider: StringProvider): List<ListModel> =
        setlist.withStandardErrorAndLoading(
            loadingType = LoadingType.TEXT_CAPTION_IMAGE,
            loadingItemCount = LOADING_ITEM_COUNT,
            loadingWithHeader = false,
        ) {
            if (data == null) {
                return@withStandardErrorAndLoading listOf(
                    EmptyStateListModel(
                        icon = Icon.QueueMusic,
                        explanation = stringProvider.getString(VglsStringId.SETLIST_NOT_FOUND),
                        showCrossOut = true,
                    )
                )
            }

            entries.withStandardErrorAndLoading(
                loadingType = LoadingType.TEXT_CAPTION_IMAGE,
                loadingItemCount = LOADING_ITEM_COUNT,
                loadingWithHeader = false,
            ) {
                offlineSection(offline, hasEntries = data.isNotEmpty(), stringProvider) + if (data.isEmpty()) {
                    listOf(
                        EmptyStateListModel(
                            icon = Icon.QueueMusic,
                            explanation = stringProvider.getString(VglsStringId.CTA_SETLIST_EMPTY),
                            showCrossOut = false,
                        )
                    )
                } else {
                    data.map { entry -> entryRow(entry, stringProvider) }
                }
            }
        }

    private fun entryRow(entry: SetlistEntry, stringProvider: StringProvider): ListModel {
        val song = entry.song
        return ImageNameCaptionListModel(
            dataId = entry.id,
            name = song?.name ?: stringProvider.getString(VglsStringId.LABEL_UNKNOWN_SONG),
            caption = song?.gameName ?: "",
            sourceInfo = song?.thumbnail() ?: SourceInfo(null),
            imagePlaceholder = Icon.Description,
            clickAction = song?.let { SetlistAction.EntryClicked(it.id) } ?: SageAction.Noop,
        )
    }

    private fun Song.thumbnail() = SourceInfo(
        PdfConfigById(
            documentId = id,
            pageNumber = 0,
            isAltSelected = false,
            pdfSize = PdfSize.THUMBNAIL,
            cacheVersion = lastModifiedOnServer,
        )
    )

    private companion object {
        const val LOADING_ITEM_COUNT = 3
    }
}
