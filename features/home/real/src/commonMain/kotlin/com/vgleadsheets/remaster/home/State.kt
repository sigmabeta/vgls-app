package com.vgleadsheets.remaster.home

import com.vgleadsheets.strings.VglsStringId
import kotlinx.collections.immutable.persistentListOf
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.ui.StringProvider

data class State(
    val moduleStatesByPriority: Map<ModuleDetails, LCE<HomeModuleState>> = emptyMap(),
    val sectionOrder: HomeSectionOrder = ArrivalHomeSectionOrder,
) : ListState() {
    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(VglsStringId.APP_NAME),
        shouldShowBack = false,
    )

    /**
     * This state after [module] reports [report]. [LCE.Uninitialized] is not a report. A module's first
     * report moves it behind the modules that reported before it, so sections of equal rank keep the
     * order their modules reported in.
     */
    fun withReport(module: ModuleDetails, report: LCE<HomeModuleState>): State = when {
        report == LCE.Uninitialized -> this

        moduleStatesByPriority[module] == LCE.Uninitialized ->
            copy(moduleStatesByPriority = moduleStatesByPriority - module + (module to report))

        else -> copy(moduleStatesByPriority = moduleStatesByPriority + (module to report))
    }

    override fun toListItems(stringProvider: StringProvider): List<ListModel> {
        if (moduleStatesByPriority.isEmpty()) {
            return persistentListOf()
        }

        val sortedModuleStatesByPriority = moduleStatesByPriority
            .entries
            .sortedWith(compareBy({ it.key.priority }, { sectionOrder.rankOf(it.key) }))

        // The list keeps its first visible item where it is when items arrive above it, so a section that
        // arrived above sections already shown would open Home scrolled down. Nothing after a module that
        // has not reported is shown until it does.
        val reportedModuleStates = sortedModuleStatesByPriority
            .takeWhile { it.value != LCE.Uninitialized }

        val highestStillLoadingPriority = reportedModuleStates
            .firstOrNull {
                val stateLCE = it.value
                stateLCE is LCE.Content && stateLCE.data.isLoading
            }
            ?.key
            ?.priority

        val prioritiesToShow = reportedModuleStates
            // Counter-intuitive verbally, but makes sense numerical
            .filter { it.key.priority.ordinal - 1 <= (highestStillLoadingPriority?.ordinal ?: Int.MAX_VALUE) }

        // For debugging
        // println("Showing states. Highest still loading prio $highestStillLoadingPriority")
        // prioritiesToShow.forEach { entry ->
        //     println("${entry.key.priority} || ${entry.value.javaClass.simpleName} || ${entry.key.name} ")
        // }

        val statesToShow = prioritiesToShow
            .map { it.value }

        return statesToShow
            .map { it.toListItems() }
            .flatten()
    }

    @Suppress("MagicNumber")
    private fun LCE<HomeModuleState>.toListItems() = withStandardErrorAndLoading(
        loadingType = LoadingType.TEXT_CAPTION_IMAGE,
    ) {
        this.data.toListItems()
    }

    companion object {
        /** The state Home opens with: none of [modules] has reported yet. */
        fun awaiting(modules: List<ModuleDetails>, sectionOrder: HomeSectionOrder) = State(
            moduleStatesByPriority = modules.associateWith<ModuleDetails, LCE<HomeModuleState>> { LCE.Uninitialized },
            sectionOrder = sectionOrder,
        )
    }
}
