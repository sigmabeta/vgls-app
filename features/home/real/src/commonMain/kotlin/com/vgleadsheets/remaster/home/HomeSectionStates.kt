package com.vgleadsheets.remaster.home

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.asLce
import net.sigmabeta.sage.home.HomeModuleSection

/** How many placeholders each of Home's sections shows while it loads. */
internal const val HOME_LOADING_ITEM_COUNT = 5

/**
 * The states of the Home module named [id] whose sections these are: loading first, so that Home hears
 * from the module promptly, then each section, or the failure.
 *
 * A `null` section means there is nothing to show at the moment. It becomes a reported
 * [LCE.Uninitialized], which hides the section without holding back the ones below it.
 *
 * A cancellation that is not the collector's own is a failure too. [asLce] rethrows it, which would end
 * a started module's collection and leave its section loading for as long as the app runs.
 */
internal fun Flow<HomeModuleSection?>.asSectionStates(id: String): Flow<LCE<HomeModuleSection>> {
    val operation = "home.$id.load"
    return asLce(operation)
        .catch { cancellation ->
            currentCoroutineContext().ensureActive()
            emit(LCE.Error(operation, cancellation))
        }
        .map { state ->
            when (state) {
                is LCE.Content -> state.data?.let { LCE.Content(it) } ?: LCE.Uninitialized
                is LCE.Loading -> state
                is LCE.Error -> state
                LCE.Uninitialized -> LCE.Uninitialized
            }
        }
}
