package com.vgleadsheets.ui.viewer

/**
 * The places (indices into the reader's readable entries) whose Sheet may be on screen, so a landed
 * update must not be swapped into them yet. [pageCounts] are each entry's Pages as the catalog says,
 * [focusedEntry] and [focusedPage] where the strip's Focused page is, and [pagesInView] how many
 * Pages the viewport holds side by side at the fitted size (1 in portrait).
 *
 * The strip doesn't say what it shows, so this is a bound from what the reader knows:
 *
 * - the focused entry and its neighbours always count, as a swipe in progress shows a neighbour's
 *   edge in any viewport;
 * - so does every entry with a Page within [pagesInView] Pages of the Focused page, either way:
 *   unzoomed, the viewport can show no Page farther away than that, and zoomed in it shows fewer.
 *
 * In portrait that is the focused entry and its neighbours. A retained copy can have other Pages than
 * the catalog says, which this can't see; the neighbours are counted whatever their Pages.
 */
internal fun entriesMaybeOnScreen(
    pageCounts: List<Int>,
    focusedEntry: Int,
    focusedPage: Int,
    pagesInView: Int,
): Set<Int> {
    if (focusedEntry !in pageCounts.indices) return pageCounts.indices.toSet()
    val onScreen = (focusedEntry - 1..focusedEntry + 1).filterTo(mutableSetOf()) { it in pageCounts.indices }
    val pagesAfterFocus = pageCounts[focusedEntry].coerceAtLeast(1) - 1 - focusedPage
    onScreen += entriesWithin(pageCounts, focusedEntry, step = 1, reach = pagesInView - pagesAfterFocus)
    onScreen += entriesWithin(pageCounts, focusedEntry, step = -1, reach = pagesInView - focusedPage)
    return onScreen
}

/** The entries from [from] onwards in the direction of [step] that start within [reach] Pages. */
private fun entriesWithin(pageCounts: List<Int>, from: Int, step: Int, reach: Int): List<Int> {
    val within = mutableListOf<Int>()
    var left = reach
    var index = from + step
    while (left > 0 && index in pageCounts.indices) {
        within += index
        left -= pageCounts[index].coerceAtLeast(1)
        index += step
    }
    return within
}
