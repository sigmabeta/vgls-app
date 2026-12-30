package com.vgleadsheets.remaster.home

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.list.DelayManager
import kotlin.random.Random

/**
 * This module with its states collected once, from now on, in [scope]. Every Home that opens gets the
 * latest state at once, so a reopened Home doesn't load again. Until the module publishes its first
 * state the returned module's flow emits nothing at all, which Home takes as "has not reported yet".
 */
fun HomeModule.startedIn(
    scope: CoroutineScope,
    dispatchers: SageDispatchers,
    delayManager: DelayManager,
): HomeModule = StartedHomeModule(
    module = this,
    states = state()
        .withDebugJitter(delayManager)
        .flowOn(dispatchers.disk)
        .conflate()
        .shareIn(scope, SharingStarted.Eagerly, replay = 1),
)

private class StartedHomeModule(
    module: HomeModule,
    private val states: Flow<LCE<HomeModuleSection>>,
) : HomeModule by module {
    override fun state() = states
}

/**
 * Debug-only jitter on every state after the first: it postpones when a state lands, never what the
 * state contains, so it stays on the system RNG rather than going through [RandomProvider].
 */
private fun <T> Flow<T>.withDebugJitter(delayManager: DelayManager): Flow<T> = flow {
    var isFirst = true
    collect { state ->
        if (!isFirst && delayManager.shouldDelay()) {
            delay(Random.nextLong(MIN_JITTER_MILLIS, MAX_JITTER_MILLIS))
        }
        isFirst = false
        emit(state)
    }
}

private const val MIN_JITTER_MILLIS = 1000L
private const val MAX_JITTER_MILLIS = 5000L
