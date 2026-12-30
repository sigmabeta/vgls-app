package com.vgleadsheets.remaster.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.home.HomeModuleSection
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeSectionStatesTest {
    @Test
    fun aCancellationThatIsNotTheCollectorsOwnIsAFailure() = runTest {
        val stray = CancellationException("stray")

        val states = flow<HomeModuleSection?> { throw stray }.asSectionStates("Stray").toList()

        assertEquals(listOf(LCE.Loading("home.Stray.load"), LCE.Error("home.Stray.load", stray)), states)
    }

    @Test
    fun theCollectorsOwnCancellationIsNotAFailure() = runTest {
        val seen = mutableListOf<LCE<HomeModuleSection>>()
        val collection = flow<HomeModuleSection?> { awaitCancellation() }
            .asSectionStates("Cancelled")
            .onEach { seen += it }
            .launchIn(this)
        runCurrent()

        collection.cancel()
        runCurrent()

        assertEquals(listOf(LCE.Loading("home.Cancelled.load")), seen)
    }
}
