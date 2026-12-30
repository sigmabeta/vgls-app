package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.SongHistoryEntry
import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HOME_LOADING_ITEM_COUNT
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.ageOfMillis
import com.vgleadsheets.remaster.home.asSectionStates
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.strings.VglsStringId
import dev.zacsweers.metro.Inject
import kotlin.time.Duration.Companion.days
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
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
class RecentSongsModule(
    private val songHistoryRepository: SongHistoryRepository,
    private val stringProvider: StringProvider,
    private val timeProvider: TimeProvider,
) : HomeModule {
    override val id = "RecentSongsModule"
    override val priority = Priority.HIGH.ordinal
    override val singleItemAsCard = true
    override val loadingType = LoadingType.PAGE
    override val loadingItemCount = HOME_LOADING_ITEM_COUNT

    override fun state() = songHistoryRepository
        .getRecentSongs()
        .take(1)
        .map { pairs ->
            HomeModuleSection(
                title = stringProvider.getString(VglsStringId.HOME_SECTION_RECENT_SONGS),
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
                                clickAction = Action.RecentSongClicked(song.id),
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
    private fun shouldShow(pairs: List<Pair<SongHistoryEntry, Song>>): Boolean {
        if (pairs.size < MINIMUM_ITEMS) {
            return false
        }

        if (!pairs.areNewEnough()) {
            return false
        }

        return true
    }

    private fun List<Pair<SongHistoryEntry, Song>>.areNewEnough(): Boolean =
        any { timeProvider.ageOfMillis(it.first.timeMs) <= MAXIMUM_AGE }

    companion object {
        private const val MINIMUM_ITEMS = 2
        private val MAXIMUM_AGE = 4.days
    }
}
