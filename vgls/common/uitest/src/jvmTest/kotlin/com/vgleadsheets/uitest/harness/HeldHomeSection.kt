package com.vgleadsheets.uitest.harness

import com.vgleadsheets.remaster.home.Priority
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.GridImageListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.ui.Icon

/**
 * A Home section of [Priority.MID], above the sections the fake catalogue fills, that a spec can hold
 * back. Left alone it reports at once that it has nothing to show, so Home looks as it does in the
 * apps. Held, it reports nothing at all, like a section whose module is slow to start, until the spec
 * releases it with something to show.
 */
class HeldHomeSection : HomeModule {
    override val id = "HeldHomeSection"
    override val priority = Priority.MID.ordinal
    override val loadingType = LoadingType.SQUARE

    /** Whether the section shows; `null` while it is held. */
    private val shown = MutableStateFlow<Boolean?>(false)

    /** Reports nothing until [release]. Call it before Home opens. */
    fun hold() {
        shown.value = null
    }

    /** Reports the section, with something to show. */
    fun release() {
        shown.value = true
    }

    override fun state(): Flow<LCE<HomeModuleSection>> = shown
        .filterNotNull()
        .map { show ->
            if (show) LCE.Content(HomeModuleSection(title = TITLE, items = ITEMS)) else LCE.Uninitialized
        }

    companion object {
        const val TITLE = "Held Section"

        private const val ITEM_COUNT = 3

        private val ITEMS = (1L..ITEM_COUNT).map { id ->
            GridImageListModel(
                dataId = id,
                name = "Held item $id",
                sourceInfo = SourceInfo(null),
                imagePlaceholder = Icon.Album,
                clickAction = SageAction.Noop,
            )
        }.toImmutableList()
    }
}
