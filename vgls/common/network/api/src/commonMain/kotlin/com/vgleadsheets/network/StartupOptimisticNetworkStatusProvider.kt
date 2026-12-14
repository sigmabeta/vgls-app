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
 *
 * While the grace reports ONLINE for a really offline device, requests are attempted as usual and
 * can fail with I/O errors; a Sheet retention background update that fails then keeps its normal
 * bounded failure backoff, after which the app is OFFLINE and background updates wait again.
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
            if (delegate.status.value == NetworkStatus.OFFLINE) {
                val firstNonOffline = withTimeoutOrNull(grace) {
                    delegate.status.first { it != NetworkStatus.OFFLINE }
                }
                current.value = firstNonOffline ?: delegate.status.value
            }
            // After settling (including on timeout), mirror every delegate value, even OFFLINE.
            delegate.status.collect { value -> current.value = value }
        }
    }

    override suspend fun checkApiAvailability() = delegate.checkApiAvailability()

    private companion object {
        val DEFAULT_GRACE = 1.seconds
    }
}
