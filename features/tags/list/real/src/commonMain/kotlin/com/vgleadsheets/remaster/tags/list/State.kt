package com.vgleadsheets.remaster.tags.list

import com.vgleadsheets.model.tag.TagKey
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.NameCaptionListModel
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.ui.StringProvider

data class State(
    val tagKeys: LCE<List<TagKey>> = LCE.Uninitialized,
) : ListState() {
    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(VglsStringId.SCREEN_TITLE_BROWSE_TAGS)
    )

    override fun toListItems(stringProvider: StringProvider) = tagKeys.withStandardErrorAndLoading(
        loadingType = LoadingType.TEXT_CAPTION,
        loadingWithHeader = false
    ) {
        data.map { tagKey ->
            NameCaptionListModel(
                dataId = tagKey.id,
                name = tagKey.name,
                caption = tagKey.captionText(),
                clickAction = Action.TagKeyClicked(tagKey.id),
            )
        }
    }

    /** The detail screen lists every value; the row keeps one short secondary datum. */
    private fun TagKey.captionText(): String = values?.firstOrNull()?.name.orEmpty()
}
