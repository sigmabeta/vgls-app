package com.vgleadsheets.remaster.parts

import com.vgleadsheets.model.Part
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.components.IconNameValueListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.RowGlyph
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

data class State(
    val selectedPart: Part? = null
) : ListState() {
    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(VglsStringId.SCREEN_TITLE_PART_SELECTOR),
        shouldShowBack = true
    )

    override fun toListItems(stringProvider: StringProvider): List<ListModel> = Part
        .entries
        .map { PartSelectorOption.valueOf(it.name) }
        .map {
            IconNameValueListModel(
                dataId = it.name.hashCode().toLong(),
                name = stringProvider.getString(it.longResId),
                leading = RowGlyph.Registry(Icon.Description),
                clickAction = Action.PartSelected(it),
                active = it.apiId == selectedPart?.apiId
            )
        }
}
