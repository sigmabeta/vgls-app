package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.model.history.TagValuePlayCount
import com.vgleadsheets.model.tag.TagValue
import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HOME_LOADING_ITEM_COUNT
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.asSectionStates
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.strings.VglsStringId
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.NameCaptionListModel
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.ui.StringProvider

@Inject
class MostPlaysTagValuesModule(
    private val songHistoryRepository: SongHistoryRepository,
    private val stringProvider: StringProvider,
) : HomeModule {
    override val id = "MostPlaysTagValuesModule"
    override val priority = Priority.HIGH.ordinal
    override val singleItemAsCard = true
    override val loadingType = LoadingType.PAGE
    override val loadingItemCount = HOME_LOADING_ITEM_COUNT

    @Suppress("MagicNumber")
    override fun state() = songHistoryRepository
        .getMostPlaysTagValues()
        .map { list ->
            list.filter { it.first.playCount > 4 }
                .take(10)
                .distinctBy { it.second.id }
        }
        .map { pairs ->
            HomeModuleSection(
                title = stringProvider.getString(VglsStringId.HOME_SECTION_MOST_PLAYS_TAG_VALUES),
                items = pairs
                    .map { it.second }
                    .map { tagValue ->
                        NameCaptionListModel(
                            dataId = tagValue.id,
                            name = tagValue.name,
                            caption = tagValue.tagKeyName,
                            clickAction = Action.MostPlaysTagValueClicked(tagValue.id),
                        )
                    }
                    .toImmutableList(),
            ).takeIf { shouldShow(pairs) }
        }
        .asSectionStates(id)

    @Suppress("ReturnCount")
    private fun shouldShow(pairs: List<Pair<TagValuePlayCount, TagValue>>): Boolean = pairs.size >= MINIMUM_ITEMS

    companion object {
        private const val MINIMUM_ITEMS = 5
    }
}
