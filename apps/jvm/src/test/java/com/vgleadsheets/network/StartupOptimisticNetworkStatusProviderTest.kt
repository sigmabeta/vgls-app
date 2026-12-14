package com.vgleadsheets.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class StartupOptimisticNetworkStatusProviderTest {
    private val scheduler = TestCoroutineScheduler()
    private val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(scheduler))
    private val delegate = FakeNetwork(NetworkStatus.OFFLINE)
    private var checks = 0

    private fun provider() = StartupOptimisticNetworkStatusProvider(
        delegate = delegate,
        scope = scope,
        grace = 1_000.milliseconds,
    )

    private fun runCurrent() = scheduler.runCurrent()

    private fun advanceTimeBy(millis: Long) {
        scheduler.advanceTimeBy(millis)
        scheduler.runCurrent()
    }

    @Test
    fun anOfflineStartStaysOptimisticUntilTheGraceEndsThenReportsOffline() {
        val provider = provider()
        runCurrent()

        assertEquals(NetworkStatus.ONLINE, provider.status.value)
        advanceTimeBy(999)
        assertEquals(NetworkStatus.ONLINE, provider.status.value)
        advanceTimeBy(1)

        assertEquals(NetworkStatus.OFFLINE, provider.status.value)
        scope.cancel()
    }

    @Test
    fun aRealOnlineSignalEndsTheOptimismAndLaterOfflineTransitionsShowAtOnce() {
        val provider = provider()
        runCurrent()
        delegate.current.value = NetworkStatus.ONLINE
        runCurrent()
        assertEquals(NetworkStatus.ONLINE, provider.status.value)

        delegate.current.value = NetworkStatus.OFFLINE
        runCurrent()

        assertEquals(NetworkStatus.OFFLINE, provider.status.value)
        scope.cancel()
    }

    @Test
    fun anAlreadyOnlineProviderIsMirroredAtOnceIncludingLaterOfflineTransitions() {
        val online = FakeNetwork(NetworkStatus.ONLINE)
        val provider = StartupOptimisticNetworkStatusProvider(online, scope)
        runCurrent()
        assertEquals(NetworkStatus.ONLINE, provider.status.value)

        online.current.value = NetworkStatus.OFFLINE
        runCurrent()

        assertEquals(NetworkStatus.OFFLINE, provider.status.value)
        scope.cancel()
    }

    @Test
    fun anOnlineBlipBeforeTheCollectorSubscribesDoesNotLeaveTheWrapperOnline() {
        val racing = RacingNetwork()
        val provider = StartupOptimisticNetworkStatusProvider(
            delegate = racing,
            scope = scope,
            grace = 1_000.milliseconds,
        )
        runCurrent()
        racing.turnOnlineOnNextRead = true

        advanceTimeBy(1_000)

        assertEquals(NetworkStatus.OFFLINE, provider.status.value)
        scope.cancel()
    }

    @Test
    fun anOnlineNoInternetProviderIsNotHidden() {
        val provider = StartupOptimisticNetworkStatusProvider(
            FakeNetwork(NetworkStatus.ONLINE_NO_INTERNET),
            scope,
        )

        assertEquals(NetworkStatus.ONLINE_NO_INTERNET, provider.status.value)
        scope.cancel()
    }

    @Test
    fun checkingApiAvailabilityAsksTheDelegate() {
        val provider = StartupOptimisticNetworkStatusProvider(
            object : NetworkStatusProvider {
                override val status: StateFlow<NetworkStatus> = MutableStateFlow(NetworkStatus.ONLINE)

                override suspend fun checkApiAvailability() {
                    checks++
                }
            },
            scope,
        )

        runBlocking { provider.checkApiAvailability() }

        assertEquals(1, checks)
        scope.cancel()
    }

    /**
     * Reports ONLINE once when read on demand after the grace, then immediately drops OFFLINE before
     * the wrapper's collector subscribes, reproducing the timeout-to-subscribe race.
     */
    @OptIn(ExperimentalCoroutinesApi::class, ExperimentalForInheritanceCoroutinesApi::class)
    private class RacingNetwork : NetworkStatusProvider {
        private val current = MutableStateFlow(NetworkStatus.OFFLINE)
        var turnOnlineOnNextRead = false

        override val status: StateFlow<NetworkStatus> = object : StateFlow<NetworkStatus> {
            override val value: NetworkStatus
                get() {
                    val now = current.value
                    if (turnOnlineOnNextRead && now == NetworkStatus.OFFLINE) {
                        turnOnlineOnNextRead = false
                        current.value = NetworkStatus.ONLINE
                        current.value = NetworkStatus.OFFLINE
                        return NetworkStatus.ONLINE
                    }
                    return now
                }

            override val replayCache: List<NetworkStatus> get() = current.replayCache

            override suspend fun collect(collector: FlowCollector<NetworkStatus>): Nothing =
                current.collect(collector)
        }

        override suspend fun checkApiAvailability() = Unit
    }

    private class FakeNetwork(initial: NetworkStatus) : NetworkStatusProvider {
        val current = MutableStateFlow(initial)
        override val status: StateFlow<NetworkStatus> get() = current

        override suspend fun checkApiAvailability() = Unit
    }
}
