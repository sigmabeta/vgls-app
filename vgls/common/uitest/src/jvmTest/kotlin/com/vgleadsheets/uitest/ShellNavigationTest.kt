package com.vgleadsheets.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** The app's tabs: which show where, Back at a tab's root, and a tab reopening at its root. */
@OptIn(ExperimentalTestApi::class)
class ShellNavigationTest {
    @Test
    fun aCompactWindowLeavesTheRailOnlyTabsOutOfTheBottomBar() = runVglsUiTest {
        setWindowSize(width = COMPACT_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")

        assertEquals(1, navItems(NAV_BAR, "Home"))
        assertEquals(1, navItems(NAV_BAR, "Browse"))
        assertEquals(1, navItems(NAV_BAR, "Search"))
        assertEquals(0, navItems(NAV_BAR, "Favorites"))
        assertEquals(0, navItems(NAV_BAR, "Setlists"))
        assertEquals(0, ui.onAllNodes(hasTestTag(NAV_RAIL)).fetchSemanticsNodes().size)
    }

    @Test
    fun aWideWindowShowsEveryTabInTheRail() = runVglsUiTest {
        setWindowSize(width = WIDE_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")

        listOf("Home", "Browse", "Favorites", "Setlists", "Search").forEach { label ->
            assertEquals(1, navItems(NAV_RAIL, label), "$label in the rail")
        }
        assertEquals(0, ui.onAllNodes(hasTestTag(NAV_BAR)).fetchSemanticsNodes().size)
    }

    @Test
    fun backFromTheFavoritesRootSelectsHome() = runVglsUiTest {
        setWindowSize(width = WIDE_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Favorites")
        awaitRoute("favorites")

        goBack()

        awaitRoute("home")
        ui.waitUntil(timeoutMillis = SELECTION_TIMEOUT_MS) { selectedNavItems(NAV_RAIL, "Home") == 1 }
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

    private fun VglsUiTest.navItems(container: String, label: String): Int =
        ui.onAllNodes(hasText(label) and hasAnyAncestor(hasTestTag(container))).fetchSemanticsNodes().size

    private fun VglsUiTest.selectedNavItems(container: String, label: String): Int {
        val selected: SemanticsMatcher = hasText(label) and isSelected() and hasAnyAncestor(hasTestTag(container))
        return ui.onAllNodes(selected).fetchSemanticsNodes().size
    }

    private companion object {
        /** SAGE's navigation scaffold tags its bottom bar and rail with these. */
        const val NAV_BAR = "sage-nav-bar"
        const val NAV_RAIL = "sage-nav-rail"

        val COMPACT_WIDTH = 400.dp
        val WIDE_WIDTH = 1024.dp
        val WINDOW_HEIGHT = 480.dp

        const val SELECTION_TIMEOUT_MS = 10_000L
    }
}
