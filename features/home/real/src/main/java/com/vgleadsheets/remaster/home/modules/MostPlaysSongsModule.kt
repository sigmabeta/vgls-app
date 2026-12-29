package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.SongPlayCount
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
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.SheetPageCardListModel
import net.sigmabeta.sage.components.SheetPageListModel
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.StringProvider

@Inject
class MostPlaysSongsModule(
    private val songHistoryRepository: SongHistoryRepository,
    private val stringProvider: StringProvider,
    private val randomProvider: RandomProvider,
    private val timeProvider: TimeProvider,
) : HomeModule {
    override val id = "MostPlaysSongsModule"
    override val priority = Priority.HIGH.ordinal
    override val singleItemAsCard = true
    override val loadingType = LoadingType.PAGE
    override val loadingItemCount = HOME_LOADING_ITEM_COUNT

    override fun state() = songHistoryRepository
        .getMostPlaysSongs()
        .map { list ->
            list.filter { it.first.playCount > 1 }
                .shuffled(randomProvider.randomFor(id))
                .distinctBy { it.second.id }
        }
        .map { pairs ->
            HomeModuleSection(
                title = stringProvider.getString(VglsStringId.HOME_SECTION_MOST_PLAYS_SONGS),
                items = pairs
                    .map { it.second }
                    .map { song ->
                        SheetPageCardListModel(
                            SheetPageListModel(
                                dataId = song.id,
                                title = song.name,
                                pdfConfigById = PdfConfigById(
                                    documentId = song.id,
                                    pageNumber = 0,
                                    isAltSelected = false,
                                    pdfSize = PdfSize.MEDIUM,
                                    cacheVersion = song.lastModifiedOnServer,
                                ),
                                gameName = song.gameName,
                                clickAction = Action.MostPlaysSongClicked(song.id),
                                composers = persistentListOf(),
                                pageNumber = 0,
                            )
                        )
                    }
                    .toImmutableList(),
            ).takeIf { shouldShow(pairs) }
        }
        .asSectionStates(id)

    @Suppress("ReturnCount")
    private fun shouldShow(pairs: List<Pair<SongPlayCount, Song>>): Boolean {
        if (pairs.size < MINIMUM_ITEMS) {
            return false
        }

        if (!pairs.areOldEnough()) {
            return false
        }

        return true
    }

    private fun List<Pair<SongPlayCount, Song>>.areOldEnough() = none {
        val recordAge = timeProvider.ageOfMillis(it.first.mostRecentPlay)
        val minimumAge = MINIMUM_AGE_DAYS.days

        recordAge < minimumAge
    }

    companion object {
        private const val MINIMUM_ITEMS = 5
        private const val MINIMUM_AGE_DAYS = 3L
    }
}
