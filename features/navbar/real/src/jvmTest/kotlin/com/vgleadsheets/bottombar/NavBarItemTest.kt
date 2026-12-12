package com.vgleadsheets.bottombar

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Which destinations each navigation layout offers. Wide layouts show the rail; compact ones show the
 * bottom bar, which has room only for the main tabs.
 */
class NavBarItemTest {
    @Test
    fun theWideRailOffersFavoritesAndSetlists() {
        assertEquals(
            listOf("home", "browse", "favorites", "setlists", "search"),
            NavBarItem.RAIL_ITEMS.map { it.route },
        )
    }

    @Test
    fun theCompactBottomBarOffersOnlyTheMainTabs() {
        assertEquals(
            listOf("home", "browse", "search"),
            NavBarItem.BOTTOM_BAR_ITEMS.map { it.route },
        )
    }
}
