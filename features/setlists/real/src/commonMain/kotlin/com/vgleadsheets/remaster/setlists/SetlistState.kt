package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.EmptyStateListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.list.ColumnType
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

/** One Setlist: its name, and its running order (always empty until Songs can be added). */
data class SetlistState(
    val setlist: LCE<Setlist?> = LCE.Uninitialized,
) : ListState() {
    override val columnType = ColumnType.One

    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = (setlist as? LCE.Content)?.data?.name
    )

    override fun toListItems(stringProvider: StringProvider): List<ListModel> = setlist.withStandardErrorAndLoading(
        loadingType = LoadingType.TEXT_CAPTION_IMAGE,
        loadingItemCount = LOADING_ITEM_COUNT,
        loadingWithHeader = false,
    ) {
        val explanation = if (data == null) VglsStringId.SETLIST_NOT_FOUND else VglsStringId.CTA_SETLIST_EMPTY
        listOf(
            EmptyStateListModel(
                icon = Icon.QueueMusic,
                explanation = stringProvider.getString(explanation),
                showCrossOut = data == null,
            )
        )
    }

    private companion object {
        const val LOADING_ITEM_COUNT = 3
    }
}
