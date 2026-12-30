package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.model.IgdbImages
import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HOME_LOADING_ITEM_COUNT
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.remaster.home.asSectionStates
import com.vgleadsheets.repository.GameRepository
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
class MostSongsGamesModule(
    private val gameRepository: GameRepository,
    private val stringProvider: StringProvider,
    private val randomProvider: RandomProvider,
) : HomeModule {
    override val id = "MostSongsGamesModule"
    override val priority = Priority.LOW.ordinal
    override val singleItemAsCard = true
    override val loadingType = LoadingType.COVER
    override val loadingItemCount = HOME_LOADING_ITEM_COUNT

    @Suppress("MagicNumber")
    override fun state() = gameRepository
        .getMostSongsGames()
        .map { it.shuffled(randomProvider.randomFor(id)).take(10) }
        .map { games ->
            HomeModuleSection(
                title = stringProvider.getString(VglsStringId.HOME_SECTION_MOST_SONGS_GAMES),
                items = games.map { game ->
                    GridImageListModel(
                        dataId = game.id,
                        name = game.name,
                        sourceInfo = SourceInfo(game.imageUrl),
                        aspectRatio = IgdbImages.COVER_ASPECT_RATIO,
                        imagePlaceholder = Icon.Album,
                        clickAction = Action.MostSongsGameClicked(game.id)
                    )
                }.toImmutableList(),
            ).takeIf { games.isNotEmpty() }
        }
        .asSectionStates(id)
}
