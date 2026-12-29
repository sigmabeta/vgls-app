package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.model.Game
import com.vgleadsheets.model.IgdbImages
import com.vgleadsheets.model.history.GamePlayCount
import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HOME_LOADING_ITEM_COUNT
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.remaster.home.ageOfMillis
import com.vgleadsheets.remaster.home.asSectionStates
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.strings.VglsStringId
import dev.zacsweers.metro.Inject
import kotlin.time.Duration.Companion.days
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.components.GridImageListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

@Inject
class MostPlaysGamesModule(
    private val songHistoryRepository: SongHistoryRepository,
    private val stringProvider: StringProvider,
    private val randomProvider: RandomProvider,
    private val timeProvider: TimeProvider,
) : HomeModule {
    override val id = "MostPlaysGamesModule"
    override val priority = Priority.MID.ordinal
    override val singleItemAsCard = true
    override val loadingType = LoadingType.COVER
    override val loadingItemCount = HOME_LOADING_ITEM_COUNT

    override fun state() = songHistoryRepository
        .getMostPlaysGames()
        .map { list ->
            list.filter { it.first.playCount > 1 }
                .shuffled(randomProvider.randomFor(id))
                .distinctBy { it.second.id }
        }
        .map { pairs ->
            HomeModuleSection(
                title = stringProvider.getString(VglsStringId.HOME_SECTION_MOST_PLAYS_GAMES),
                items = pairs
                    .map { it.second }
                    .map { game ->
                        GridImageListModel(
                            dataId = game.id,
                            name = game.name,
                            sourceInfo = SourceInfo(game.imageUrl),
                            aspectRatio = IgdbImages.COVER_ASPECT_RATIO,
                            imagePlaceholder = Icon.Album,
                            clickAction = Action.MostPlaysGameClicked(game.id)
                        )
                    }
                    .toImmutableList(),
            ).takeIf { shouldShow(pairs) }
        }
        .asSectionStates(id)

    @Suppress("ReturnCount")
    private fun shouldShow(pairs: List<Pair<GamePlayCount, Game>>): Boolean {
        if (pairs.size < MINIMUM_ITEMS) {
            return false
        }

        if (!pairs.areOldEnough()) {
            return false
        }

        return true
    }

    private fun List<Pair<GamePlayCount, Game>>.areOldEnough() = none {
        val recordAge = timeProvider.ageOfMillis(it.first.mostRecentPlay)
        val minimumAge = MINIMUM_AGE_DAYS.days
        recordAge < minimumAge
    }

    companion object {
        private const val MINIMUM_ITEMS = 5
        private const val MINIMUM_AGE_DAYS = 3L
    }
}
