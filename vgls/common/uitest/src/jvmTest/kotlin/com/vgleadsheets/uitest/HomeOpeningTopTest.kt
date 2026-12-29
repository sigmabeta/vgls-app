package com.vgleadsheets.uitest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.vgleadsheets.remaster.home.ArrivalHomeSectionOrder
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.State
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingItemListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.NotifListModel
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.ui.list.ListScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Home's state, as its modules report, drawn by the list every list screen uses, with each item a plain
 * box of the height Home gives it. The list keeps its first visible item in place by key when items
 * arrive above it, so an order of reports that puts items above what Home already shows opens it
 * scrolled down.
 */
@OptIn(ExperimentalTestApi::class)
class HomeOpeningTopTest {
    @Test
    fun homeOpensAtItsFirstSectionWhenTheNotificationsReportLate() = runComposeUiTest {
        val strings = FakeStringProvider.ids()
        // Jump Back In has reported its skeleton and the sections of its priority below it have loaded:
        // enough to scroll. The notifications, above them all, have not reported yet. Home must not
        // let them land above content it already shows, however their report and Jump Back In's
        // content fall into frames.
        var state by mutableStateOf(
            State.awaiting(listOf(NOTIF, RECENT, SONGS, TAGS), ArrivalHomeSectionOrder)
                .withReport(RECENT.id, RECENT_LOADING)
                .withReport(SONGS.id, loaded("Most Plays"))
                .withReport(TAGS.id, loaded("Most Played Tags")),
        )

        setContent {
            ListScreen(
                state = state.toActual(strings),
                actionSink = ActionSink { },
                showDebug = false,
                sideMargin = 0.dp,
                modifier = Modifier,
            ) { model, _, _, modifier, _ ->
                val isHeader = model is SectionHeaderListModel ||
                    (model is LoadingItemListModel && model.loadingType == LoadingType.SECTION_HEADER)
                Box(
                    modifier
                        .fillMaxWidth()
                        .height(if (isHeader) HEADER_HEIGHT else ROW_HEIGHT)
                        .testTag(tagOf(model)),
                )
            }
        }

        waitForIdle()
        // The notifications then report their skeleton, and within one frame they turn out empty and
        // Jump Back In loads.
        state = state.withReport(NOTIF.id, NOTIF_LOADING)
        waitForIdle()
        state = state.withReport(NOTIF.id, NOTIF_EMPTY).withReport(RECENT.id, loaded("Jump Back In"))
        waitForIdle()

        val listed = state.toActual(strings).listItems.map { tagOf(it) }
        val firstTop = onNodeWithTag(listed.first()).getUnclippedBoundsInRoot().top
        assertTrue(
            firstTop >= 0.dp,
            "Home's first item, ${listed.first()}, starts $firstTop from the list's top, " +
                "and the first item shown whole is ${firstItemShownWhole()}",
        )
    }

    @Test
    fun homeStaysAtItsTopWhenTheAlreadyEmptyNotificationsFillLater() = runComposeUiTest {
        val strings = FakeStringProvider.ids()
        // The notifications have reported that they have nothing to show; Jump Back In and the
        // sections below it have loaded. A notification arriving later must not insert its section
        // above what Home already shows.
        var state by mutableStateOf(
            State.awaiting(listOf(NOTIF, RECENT, SONGS, TAGS), ArrivalHomeSectionOrder)
                .withReport(NOTIF.id, NOTIF_EMPTY)
                .withReport(RECENT.id, loaded("Jump Back In"))
                .withReport(SONGS.id, loaded("Most Plays"))
                .withReport(TAGS.id, loaded("Most Played Tags")),
        )

        setContent {
            ListScreen(
                state = state.toActual(strings),
                actionSink = ActionSink { },
                showDebug = false,
                sideMargin = 0.dp,
                modifier = Modifier,
            ) { model, _, _, modifier, _ ->
                val isHeader = model is SectionHeaderListModel ||
                    (model is LoadingItemListModel && model.loadingType == LoadingType.SECTION_HEADER)
                Box(
                    modifier
                        .fillMaxWidth()
                        .height(if (isHeader) HEADER_HEIGHT else ROW_HEIGHT)
                        .testTag(tagOf(model)),
                )
            }
        }

        waitForIdle()
        val firstBefore = state.toActual(strings).listItems.map { tagOf(it) }.first()

        state = state.withReport(NOTIF.id, NOTIF_SHOWN)
        waitForIdle()

        val listed = state.toActual(strings).listItems.map { tagOf(it) }
        assertEquals(firstBefore, listed.first())
        val firstTop = onNodeWithTag(listed.first()).getUnclippedBoundsInRoot().top
        assertTrue(
            firstTop >= 0.dp,
            "Home's first item, ${listed.first()}, starts $firstTop from the list's top, " +
                "and the first item shown whole is ${firstItemShownWhole()}",
        )
    }

    private fun tagOf(model: ListModel) = "$ITEM_TAG_PREFIX${model::class.simpleName}-${model.dataId}"

    /** The tag of the item nearest the top of the list that starts inside it. */
    private fun SemanticsNodeInteractionsProvider.firstItemShownWhole(): String? {
        val items = onAllNodes(
            SemanticsMatcher("a Home item") { node ->
                node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(ITEM_TAG_PREFIX) == true
            },
        )
        return items.fetchSemanticsNodes().indices
            .map { items[it] }
            .filter { it.getUnclippedBoundsInRoot().top >= 0.dp }
            .minByOrNull { it.getUnclippedBoundsInRoot().top }
            ?.fetchSemanticsNode()
            ?.config
            ?.getOrNull(SemanticsProperties.TestTag)
    }

    private companion object {
        const val ITEM_TAG_PREFIX = "home-item-"
        val HEADER_HEIGHT = 64.dp
        val ROW_HEIGHT = 300.dp

        val NOTIF = TestModule("NotifModule", Priority.HIGHEST, showHeader = false)
        val RECENT = TestModule("RecentSongsModule", Priority.HIGH)
        val SONGS = TestModule("MostPlaysSongsModule", Priority.HIGH)
        val TAGS = TestModule("MostPlaysTagValuesModule", Priority.HIGH)

        val NOTIF_LOADING: LCE<HomeModuleSection> = LCE.Loading("load")
        val NOTIF_EMPTY: LCE<HomeModuleSection> = LCE.Uninitialized
        val NOTIF_SHOWN = loaded("")
        val RECENT_LOADING: LCE<HomeModuleSection> = LCE.Loading("load")

        /** A section with one item, which Home puts in a scroller. */
        fun loaded(title: String): LCE<HomeModuleSection> = LCE.Content(
            HomeModuleSection(
                title = title,
                items = persistentListOf(
                    NotifListModel(
                        dataId = 1L,
                        title = "Notification",
                        description = "",
                        actionLabel = "",
                        action = SageAction.Noop,
                        isError = false,
                    ),
                ),
            ),
        )
    }

    /** A module's settings, as Home's sections have them; the tests report for it. */
    private class TestModule(
        override val id: String,
        priority: Priority,
        override val showHeader: Boolean = true,
    ) : HomeModule {
        override val priority = priority.ordinal
        override val singleItemAsCard = true

        override fun state(): Flow<LCE<HomeModuleSection>> = emptyFlow()
    }
}
