package com.vgleadsheets.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps a platform [NetworkStatusProvider] that can momentarily report [NetworkStatus.OFFLINE] while
 * it is still discovering connectivity from briefly showing OFFLINE at startup.
 *
 * A provider that can answer synchronously before construction returns reports its real state at
 * once. Only when the [delegate] starts OFFLINE does this report the optimistic [NetworkStatus.ONLINE]
 * for [grace], until the delegate reports anything else or [grace] runs out; then it mirrors the
 * delegate, including every later change. Requests made during a false startup OFFLINE are therefore
 * attempted rather than rejected by the offline fail-fast plugin, as on the desktop, while a device
 * that really is offline settles to [NetworkStatus.OFFLINE] after [grace].
 */
class StartupOptimisticNetworkStatusProvider(
    private val delegate: NetworkStatusProvider,
    scope: CoroutineScope,
    private val grace: Duration = DEFAULT_GRACE,
) : NetworkStatusProvider {
    private val current = MutableStateFlow(
        if (delegate.status.value == NetworkStatus.OFFLINE) NetworkStatus.ONLINE else delegate.status.value,
    )
    override val status: StateFlow<NetworkStatus> = current.asStateFlow()

    init {
        scope.launch {
            var settled = delegate.status.value != NetworkStatus.OFFLINE
            if (!settled) {
                val firstNonOffline = withTimeoutOrNull(grace) {
                    delegate.status.first { it != NetworkStatus.OFFLINE }
                }
                if (firstNonOffline != null) {
                    settled = true
                    current.value = firstNonOffline
                } else {
                    current.value = delegate.status.value
                }
            }
            delegate.status.collect { value ->
                if (settled || value != NetworkStatus.OFFLINE) {
                    settled = true
                    current.value = value
                }
            }
        }
    }

    override suspend fun checkApiAvailability() = delegate.checkApiAvailability()

    private companion object {
        val DEFAULT_GRACE = 1.seconds
    }
}
