package com.vgleadsheets.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.unit.dp
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.ui.navscaffold.NAV_BAR_TAG
import net.sigmabeta.sage.ui.navscaffold.NAV_RAIL_TAG
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The app's tabs: which show where, Back at a tab's root, and a tab reopening at its root. */
@OptIn(ExperimentalTestApi::class)
class ShellNavigationTest {
    @Test
    fun aCompactWindowLeavesTheRailOnlyTabsOutOfTheBottomBar() = runVglsUiTest {
        setWindowSize(width = COMPACT_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")

        assertEquals(1, navItems(NAV_BAR_TAG, "Home"))
        assertEquals(1, navItems(NAV_BAR_TAG, "Browse"))
        assertEquals(1, navItems(NAV_BAR_TAG, "Search"))
        assertEquals(0, navItems(NAV_BAR_TAG, "Favorites"))
        assertEquals(0, navItems(NAV_BAR_TAG, "Setlists"))
        assertEquals(0, ui.onAllNodes(hasTestTag(NAV_RAIL_TAG)).fetchSemanticsNodes().size)
    }

    @Test
    fun aWideWindowShowsEveryTabInTheRail() = runVglsUiTest {
        setWindowSize(width = WIDE_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")

        listOf("Home", "Browse", "Favorites", "Setlists", "Search").forEach { label ->
            assertEquals(1, navItems(NAV_RAIL_TAG, label), "$label in the rail")
        }
        assertEquals(0, ui.onAllNodes(hasTestTag(NAV_BAR_TAG)).fetchSemanticsNodes().size)
    }

    @Test
    fun backFromTheFavoritesRootSelectsHome() = runVglsUiTest {
        setWindowSize(width = WIDE_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Favorites")
        awaitRoute("favorites")

        goBack()

        awaitRoute("home")
        ui.waitUntil(timeoutMillis = SELECTION_TIMEOUT_MS) { selectedNavItems(NAV_RAIL_TAG, "Home") == 1 }
    }

    @Test
    fun aTabLeftForAnotherReopensAtItsRoot() = runVglsUiTest {
        setWindowSize(width = WIDE_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("By Composer")
        awaitRoute("composers")

        clickWhenShown("Home")
        awaitRoute("home")
        clickWhenShown("Browse")

        awaitRoute("browse")
        assertExistsWhenShown("By Composer")
    }

    @Test
    fun theFavoritesAndSetlistsRootsShowTheMenuNotBack() = runVglsUiTest {
        setWindowSize(width = WIDE_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")
        val menu = graph.stringProvider.getString(VglsStringId.ACCY_CDESC_TOPBAR_MENU)
        val back = graph.stringProvider.getString(VglsStringId.ACCY_CDESC_TOPBAR_BACK)

        val favoritesTitle = graph.stringProvider.getString(VglsStringId.SCREEN_TITLE_BROWSE_FAVORITES)
        listOf(
            Triple("Favorites", "favorites", favoritesTitle),
            Triple("Setlists", "setlists", "New Setlist"),
        ).forEach { (tab, route, content) ->
            clickWhenShown(tab)
            awaitRoute(route)
            waitForContent(content)

            assertEquals(1, describedNodes(menu), "$tab root shows the menu")
            assertEquals(0, describedNodes(back), "$tab root shows no back")
        }
    }

    @Test
    fun aFavoritePushedFromBrowseShowsBackInACompactWindow() = runVglsUiTest {
        setWindowSize(width = COMPACT_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")
        val menu = graph.stringProvider.getString(VglsStringId.ACCY_CDESC_TOPBAR_MENU)
        val back = graph.stringProvider.getString(VglsStringId.ACCY_CDESC_TOPBAR_BACK)

        clickWhenShown("Browse")
        awaitRoute("browse")
        clickBrowseLink("Favorites")
        awaitRoute("favorites")
        waitForContent(graph.stringProvider.getString(VglsStringId.SCREEN_TITLE_BROWSE_FAVORITES))

        assertEquals(1, describedNodes(back), "pushed Favorites shows back")
        assertEquals(0, describedNodes(menu), "pushed Favorites shows no menu")
    }

    @Test
    fun theBrowseLinksOpenTheirScreens() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        awaitRoute("browse")

        listOf(
            "All Sheets" to "songs",
            "Favorites" to "favorites",
            "Setlists" to "setlists",
            "Offline-available" to "offline",
            "By Game" to "games",
            "By Composer" to "composers",
        ).forEach { (link, route) ->
            clickBrowseLink(link)
            awaitRoute(route)
            goBack()
            awaitRoute("browse")
        }
    }

    @Test
    fun theMenuButtonAndItsOfflineHistoryRowOpenTheirScreens() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")

        clickContentDescription("Open Settings Menu")
        awaitRoute("menu")

        waitForContent("Offline Update History")
        clickWhenShown("Offline Update History")
        awaitRoute("offline/updates")
    }

    @Test
    fun aRowInEachListOpensItsDetailScreen() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        awaitRoute("browse")
        val digest = graph.fakeDigest()

        val composer = digest.composers.first { it.composer_name == "Alona Franco" }
        clickBrowseLink("By Composer")
        awaitRoute("composers")
        clickWhenShown("Alona Franco")
        awaitRoute("composers/${composer.composer_id}")
        goBack()
        awaitRoute("composers")
        goBack()
        awaitRoute("browse")

        val game = digest.games.first { it.game_name == "A Curabitur Hendrerit" }
        clickBrowseLink("By Game")
        awaitRoute("games")
        clickWhenShown("A Curabitur Hendrerit")
        awaitRoute("games/${game.game_id}")
        goBack()
        awaitRoute("games")
        goBack()
        awaitRoute("browse")

        val song = digest.games.flatMap { it.songs }.first { it.name == "Amet" }
        clickBrowseLink("All Sheets")
        awaitRoute("songs")
        clickWhenShown("Amet")
        awaitRoute("songs/${song.id}")
    }

    @Test
    fun aTabRootLinkSelectsItsTab() = runVglsUiTest {
        setWindowSize(width = WIDE_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")

        assertTrue(openLink("vgleadsheets://favorites"))

        awaitRoute("favorites")
        ui.waitUntil(timeoutMillis = SELECTION_TIMEOUT_MS) { selectedNavItems(NAV_RAIL_TAG, "Favorites") == 1 }
    }

    @Test
    fun aDetailLinkPushesOverTheActiveTabAndBackReturnsToItsRoot() = runVglsUiTest {
        setWindowSize(width = WIDE_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        awaitRoute("browse")
        val song = songWith { true }

        assertTrue(openLink("vgleadsheets://songs/${song.id}"))

        awaitRoute("songs/${song.id}")
        assertExistsWhenShown("Add to Setlist")

        goBack()

        awaitRoute("browse")
        assertExistsWhenShown("By Composer")
        ui.waitUntil(timeoutMillis = SELECTION_TIMEOUT_MS) { selectedNavItems(NAV_RAIL_TAG, "Browse") == 1 }
    }

    private fun VglsUiTest.describedNodes(description: String): Int =
        ui.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().size

    private fun VglsUiTest.navItems(container: String, label: String): Int =
        ui.onAllNodes(hasText(label) and hasAnyAncestor(hasTestTag(container))).fetchSemanticsNodes().size

    private fun VglsUiTest.selectedNavItems(container: String, label: String): Int {
        val selected: SemanticsMatcher = hasText(label) and isSelected() and hasAnyAncestor(hasTestTag(container))
        return ui.onAllNodes(selected).fetchSemanticsNodes().size
    }

    private companion object {
        val COMPACT_WIDTH = 400.dp
        val WIDE_WIDTH = 1024.dp
        val WINDOW_HEIGHT = 480.dp

        const val SELECTION_TIMEOUT_MS = 10_000L
    }
}
