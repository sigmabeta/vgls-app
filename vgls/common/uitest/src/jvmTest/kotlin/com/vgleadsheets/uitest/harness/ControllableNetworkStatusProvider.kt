package com.vgleadsheets.uitest.harness

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkStatusProvider

/** The network the UI specs run over: online unless a spec switches it off, and back on. */
class ControllableNetworkStatusProvider : NetworkStatusProvider {
    private val current = MutableStateFlow(NetworkStatus.ONLINE)
    override val status: StateFlow<NetworkStatus> = current.asStateFlow()

    override suspend fun checkApiAvailability() = Unit

    fun setOnline(online: Boolean) {
        current.value = if (online) NetworkStatus.ONLINE else NetworkStatus.OFFLINE
    }
}
