package com.vgleadsheets.remaster.home

import com.vgleadsheets.strings.VglsStringId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.home.HomeSectionState
import net.sigmabeta.sage.home.toListItems
import net.sigmabeta.sage.home.toSections
import net.sigmabeta.sage.home.withReport
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.ui.StringProvider

/**
 * Home's list state as its modules report. [leadingId] names the module whose items are shown at
 * the top of Home, when there are any; it is kept there when another module's later report would
 * otherwise insert items above it.
 */
data class State(
    val sections: ImmutableList<HomeSectionState> = persistentListOf(),
    val sectionOrder: HomeSectionOrder = ArrivalHomeSectionOrder,
    val leadingId: String? = null,
) : ListState() {
    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(VglsStringId.APP_NAME),
        shouldShowBack = false,
    )

    /**
     * This state after the module named [id] reports [report]. [LCE.Uninitialized] is a report too: the
     * module has nothing to show. A module's first report moves it behind the modules that reported
     * before it, so sections of equal rank keep the order their modules reported in.
     *
     * The module whose items are first shown becomes the leading one ([leadingId]). When a module stops
     * showing items, the next shown module takes its place, and when nothing is shown yet the first
     * reported section that shows items becomes the leading one.
     */
    fun withReport(id: String, report: LCE<HomeModuleSection>): State {
        val isFirstReport = sections.any { it.id == id && !it.hasEmitted }
        val reported = sections.withReport(id, report)
        val updated = copy(sections = if (isFirstReport) reported.withLast(id) else reported)
        val shownIds = updated.shownSections().map { it.id }
        return updated.copy(leadingId = leadingId?.takeIf { it in shownIds } ?: shownIds.firstOrNull())
    }

    // The list keeps its first visible item where it is when items arrive above it, so a section
    // that arrives above sections already shown would open Home scrolled down. The leading section
    // stays first, and nothing after a module that has not reported is shown until it does.
    override fun toListItems(stringProvider: StringProvider): List<ListModel> =
        shownSections().flatMap { it.toListItems() }

    private fun shownSections(): List<HomeSectionState> {
        val reportedSections = sections
            .sortedWith(compareBy({ it.priority }, { sectionOrder.rankOf(it.id) }))
            .takeWhile { it.hasEmitted }

        val highestLoadingPriority = reportedSections.firstOrNull { it.lce is LCE.Loading }?.priority

        val visibleSections = reportedSections
            // A lower value is a higher priority: this hides what is more than one below the loading one.
            .filter { highestLoadingPriority == null || it.priority <= highestLoadingPriority + 1 }
            .filter { it.toListItems().isNotEmpty() }

        val (leading, others) = visibleSections.partition { it.id == leadingId }
        return leading + others
    }

    private fun ImmutableList<HomeSectionState>.withLast(id: String): ImmutableList<HomeSectionState> {
        val (last, others) = partition { it.id == id }
        return (others + last).toImmutableList()
    }

    companion object {
        /** The state Home opens with: none of [modules] has reported yet. */
        fun awaiting(modules: List<HomeModule>, sectionOrder: HomeSectionOrder) = State(
            sections = modules.toSections(),
            sectionOrder = sectionOrder,
        )
    }
}
