package io.rudione.chatone.util.network

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

enum class NetworkSignal { Lost, Shifted }

fun NetworkMonitor.signals(): Flow<NetworkSignal> = flow {
    var previous = status.value
    status.collect { current ->
        current.signalSince(previous)?.let { emit(it) }
        previous = current
    }
}

private fun NetworkStatus.signalSince(previous: NetworkStatus): NetworkSignal? = when {
    this == previous -> null
    available == false -> NetworkSignal.Lost
    previous.available != null || wakeVersion != previous.wakeVersion -> NetworkSignal.Shifted
    else -> null
}
