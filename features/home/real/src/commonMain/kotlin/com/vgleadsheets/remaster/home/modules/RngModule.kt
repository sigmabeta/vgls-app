package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HOME_LOADING_ITEM_COUNT
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.asSectionStates
import com.vgleadsheets.strings.VglsStringId
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import net.sigmabeta.sage.components.GridImageListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

@Inject
class RngModule(
    private val stringProvider: StringProvider,
) : HomeModule {
    override val id = "RngModule"
    override val priority = Priority.LOWEST.ordinal
    override val singleItemAsCard = true
    override val loadingType = LoadingType.SQUARE
    override val loadingItemCount = HOME_LOADING_ITEM_COUNT

    override fun state() = flowOf(content())
        .asSectionStates(id)

    // Public for use in composable previews only
    fun content() = HomeModuleSection(
        title = stringProvider.getString(VglsStringId.HOME_SECTION_RNG),
        items = persistentListOf(
            GridImageListModel(
                dataId = VglsStringId.HOME_ACTION_RANDOM_SONG.hashCode().toLong(),
                name = stringProvider.getString(VglsStringId.HOME_ACTION_RANDOM_SONG),
                sourceInfo = SourceInfo(null),
                imagePlaceholder = Icon.Description,
                clickAction = Action.RandomSongClicked
            ),
            GridImageListModel(
                dataId = VglsStringId.HOME_ACTION_RANDOM_GAME.hashCode().toLong(),
                name = stringProvider.getString(VglsStringId.HOME_ACTION_RANDOM_GAME),
                sourceInfo = SourceInfo(null),
                imagePlaceholder = Icon.Album,
                clickAction = Action.RandomGameClicked
            ),
            GridImageListModel(
                dataId = VglsStringId.HOME_ACTION_RANDOM_COMPOSER.hashCode().toLong(),
                name = stringProvider.getString(VglsStringId.HOME_ACTION_RANDOM_COMPOSER),
                sourceInfo = SourceInfo(null),
                imagePlaceholder = Icon.Person,
                clickAction = Action.RandomComposerClicked
            ),
        ),
    )
}
