package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HOME_LOADING_ITEM_COUNT
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.remaster.home.asSectionStates
import com.vgleadsheets.repository.ComposerRepository
import com.vgleadsheets.strings.VglsStringId
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.components.GridImageListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

@Inject
class MostSongsComposersModule(
    private val composerRepository: ComposerRepository,
    private val stringProvider: StringProvider,
    private val randomProvider: RandomProvider,
) : HomeModule {
    override val id = "MostSongsComposersModule"
    override val priority = Priority.LOW.ordinal
    override val singleItemAsCard = true
    override val loadingType = LoadingType.SQUARE
    override val loadingItemCount = HOME_LOADING_ITEM_COUNT

    @Suppress("MagicNumber")
    override fun state() = composerRepository
        .getMostSongsComposers()
        .map { it.shuffled(randomProvider.randomFor(id)).take(10) }
        .map { composers ->
            HomeModuleSection(
                title = stringProvider.getString(VglsStringId.HOME_SECTION_MOST_SONGS_COMPOSERS),
                items = composers.map { composer ->
                    GridImageListModel(
                        dataId = composer.id,
                        name = composer.name,
                        sourceInfo = SourceInfo.ofUrls(composer.imageUrls),
                        imagePlaceholder = Icon.Person,
                        clickAction = Action.MostSongsComposerClicked(composer.id)
                    )
                }.toImmutableList(),
            ).takeIf { composers.isNotEmpty() }
        }
        .asSectionStates(id)
}
