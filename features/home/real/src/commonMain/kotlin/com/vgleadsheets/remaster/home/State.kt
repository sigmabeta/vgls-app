package com.vgleadsheets.remaster.home

import com.vgleadsheets.strings.VglsStringId
import kotlinx.collections.immutable.persistentListOf
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.ui.StringProvider

/**
 * Home's list state as its modules report. [leadingModule] is the module whose items are shown at
 * the top of Home, when there are any; it is kept there when another module's later report would
 * otherwise insert items above it.
 */
data class State(
    val moduleStatesByPriority: Map<ModuleDetails, LCE<HomeModuleState>> = emptyMap(),
    val sectionOrder: HomeSectionOrder = ArrivalHomeSectionOrder,
    val leadingModule: ModuleDetails? = null,
) : ListState() {
    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(VglsStringId.APP_NAME),
        shouldShowBack = false,
    )

    /**
     * This state after [module] reports [report]. [LCE.Uninitialized] is not a report. A module's first
     * report moves it behind the modules that reported before it, so sections of equal rank keep the
     * order their modules reported in.
     *
     * The module whose items are first shown becomes the [leadingModule]. When a module stops showing
     * items, the next shown module takes its place, and when nothing is shown yet the first reported
     * section that shows items becomes the leading module.
     */
    fun withReport(module: ModuleDetails, report: LCE<HomeModuleState>): State = when {
        report == LCE.Uninitialized -> this

        else -> {
            val updatedModuleStates = if (moduleStatesByPriority[module] == LCE.Uninitialized) {
                moduleStatesByPriority - module + (module to report)
            } else {
                moduleStatesByPriority + (module to report)
            }
            val updated = copy(moduleStatesByPriority = updatedModuleStates)
            val shownModules = updated.shownModuleStates().map { it.key }
            updated.copy(
                leadingModule = leadingModule?.takeIf { it in shownModules } ?: shownModules.firstOrNull(),
            )
        }
    }

    override fun toListItems(stringProvider: StringProvider): List<ListModel> {
        if (moduleStatesByPriority.isEmpty()) {
            return persistentListOf()
        }

        // The list keeps its first visible item where it is when items arrive above it, so a section
        // that arrives above sections already shown would open Home scrolled down. The leading module
        // stays first, and nothing after a module that has not reported is shown until it does.
        return shownModuleStates()
            .map { it.value.toListItems() }
            .flatten()
    }

    private fun shownModuleStates(): List<Map.Entry<ModuleDetails, LCE<HomeModuleState>>> {
        val sortedModuleStatesByPriority = moduleStatesByPriority
            .entries
            .sortedWith(compareBy({ it.key.priority }, { sectionOrder.rankOf(it.key) }))
            .takeWhile { it.value != LCE.Uninitialized }

        val highestStillLoadingPriority = sortedModuleStatesByPriority
            .firstOrNull {
                val stateLCE = it.value
                stateLCE is LCE.Content && stateLCE.data.isLoading
            }
            ?.key
            ?.priority

        val visibleModuleStates = sortedModuleStatesByPriority
            // Counter-intuitive verbally, but makes sense numerical
            .filter { it.key.priority.ordinal - 1 <= (highestStillLoadingPriority?.ordinal ?: Int.MAX_VALUE) }
            .filter { it.value.showsItems() }

        val leading = leadingModule?.let { module ->
            visibleModuleStates.firstOrNull { it.key == module }
        }

        return if (leading != null) {
            listOf(leading) + visibleModuleStates.filter { it.key != leading.key }
        } else {
            visibleModuleStates
        }
    }

    private fun LCE<HomeModuleState>.showsItems(): Boolean = when (this) {
        is LCE.Content -> data.shouldShow
        is LCE.Loading, is LCE.Error -> true
        LCE.Uninitialized -> false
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
