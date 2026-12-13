package com.vgleadsheets.uitest

import androidx.compose.ui.unit.dp
import com.vgleadsheets.remaster.home.HomeModuleState
import com.vgleadsheets.remaster.home.State
import com.vgleadsheets.uitest.harness.HeldHomeSection
import net.sigmabeta.sage.appcomm.LCE
import kotlin.test.Test

/** Home opens at its top, whatever order its sections report in. */
class HomeScreenTest {
    /**
     * The held section sits above the sections the fake catalogue fills. However late it reports, Home
     * shows its header at the top, not scrolled off above the sections that loaded first.
     */
    @Test
    fun aSectionThatReportsLateStillShowsAtTheTopOfHome() = runVglsUiTest(setUp = { heldHomeSection.hold() }) {
        // Short enough that Home's sections run past the bottom, as on a phone.
        setWindowSize(width = WINDOW_WIDTH, height = WINDOW_HEIGHT)
        val sectionCount = graph.homeModuleProvider.modules.size
        awaitHomeShowing("every other section loaded, with Popular Games and the catalogue's notification") { state ->
            val others = state.reports().filterKeys { it != HELD_MODULE }
            others.size == sectionCount - 1 &&
                others.values.all { it is LCE.Content && !it.data.isLoading } &&
                others.isShown(POPULAR_GAMES_MODULE) &&
                others.isShown(NOTIF_MODULE)
        }

        // The notification sits above every section; clear it, as a user would.
        graph.notifManager.notifState.value.notifs.keys.forEach { graph.notifManager.removeNotif(it) }
        awaitHomeShowing("no notification") { state -> !state.reports().isShown(NOTIF_MODULE) }

        graph.heldHomeSection.release()
        awaitHomeShowing("the held section") { state -> state.reports().isShown(HELD_MODULE) }

        assertHomeSectionHeaderShownWhole(HeldHomeSection.TITLE)
    }

    private fun State.reports(): Map<String, LCE<HomeModuleState>> =
        moduleStatesByPriority.mapKeys { (module, _) -> module.name }

    private fun Map<String, LCE<HomeModuleState>>.isShown(module: String) =
        (get(module) as? LCE.Content)?.data?.shouldShow == true

    private companion object {
        const val HELD_MODULE = "HeldHomeSection"
        const val NOTIF_MODULE = "NotifModule"
        const val POPULAR_GAMES_MODULE = "MostSongsGamesModule"

        val WINDOW_WIDTH = 1024.dp
        val WINDOW_HEIGHT = 480.dp
    }
}
