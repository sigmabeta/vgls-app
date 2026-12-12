package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.CtaListModel
import net.sigmabeta.sage.components.EmptyStateListModel
import net.sigmabeta.sage.components.IconNameCaptionListModel
import net.sigmabeta.sage.components.IconNameListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.list.ColumnType
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

/**
 * The Setlists index: New Setlist, then every Setlist, most recently updated first, each kept one
 * captioned with how ready it is for playing offline.
 *
 * With [pendingSongId] set, the same screen is the Add-to-Setlist picker: the title changes, and
 * tapping a Setlist (or New Setlist) appends that Song instead of opening the Setlist.
 */
data class SetlistsState(
    val setlists: LCE<List<Setlist>> = LCE.Uninitialized,
    val pendingSongId: Long? = null,
    /** Each kept Setlist's readiness, by id; one missing here is not kept offline. */
    val readiness: Map<Long, SetlistReadiness> = emptyMap(),
) : ListState() {
    override val columnType = ColumnType.One

    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(
            if (pendingSongId == null) {
                VglsStringId.SCREEN_TITLE_SETLISTS
            } else {
                VglsStringId.SCREEN_TITLE_SETLIST_PICKER
            }
        )
    )

    override fun toListItems(stringProvider: StringProvider): List<ListModel> = listOf(
        CtaListModel(
            icon = Icon.Plus,
            name = stringProvider.getString(VglsStringId.CTA_SETLIST_NEW),
            clickAction = SetlistsAction.NewSetlistClicked,
        )
    ) + setlistItems(stringProvider)

    private fun setlistItems(stringProvider: StringProvider) = setlists.withStandardErrorAndLoading(
        loadingType = LoadingType.TEXT_IMAGE,
        loadingItemCount = LOADING_ITEM_COUNT,
        loadingWithHeader = false,
    ) {
        if (data.isEmpty()) {
            return@withStandardErrorAndLoading listOf(
                EmptyStateListModel(
                    icon = Icon.QueueMusic,
                    explanation = stringProvider.getString(VglsStringId.CTA_SETLISTS),
                    showCrossOut = false,
                )
            )
        }

        data.map { setlist ->
            val caption = (readiness[setlist.id] ?: SetlistReadiness.NotStarted).caption(stringProvider)
            if (caption.isEmpty()) {
                IconNameListModel(
                    dataId = setlist.id,
                    name = setlist.name,
                    icon = Icon.QueueMusic,
                    clickAction = SetlistsAction.SetlistClicked(setlist.id),
                )
            } else {
                IconNameCaptionListModel(
                    dataId = setlist.id,
                    name = setlist.name,
                    caption = caption,
                    icon = Icon.QueueMusic,
                    clickAction = SetlistsAction.SetlistClicked(setlist.id),
                )
            }
        }
    }

    private companion object {
        const val LOADING_ITEM_COUNT = 3
    }
}
