package io.rudione.chatone.util.network

import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

private const val POLL_INTERVAL_MS = 5_000L
private const val WAKE_GAP_MS = 15_000L

internal actual fun observeNetworkStatus(): Flow<NetworkStatus> = flow {
    var wakeVersion = 0L
    while (currentCoroutineContext().isActive) {
        val route = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { network ->
                    network.inetAddresses.toList().filterNot { it.isLoopbackAddress || it.isLinkLocalAddress }
                        .map { "${network.name}:${it.hostAddress}" }
                }.sorted().joinToString("|")
        }.getOrNull()
        emit(NetworkStatus(available = route?.isNotEmpty(), route = route.orEmpty(), wakeVersion = wakeVersion))
        val sleptFrom = System.currentTimeMillis()
        delay(POLL_INTERVAL_MS)
        if (System.currentTimeMillis() - sleptFrom > WAKE_GAP_MS) wakeVersion++
    }
}.distinctUntilChanged().flowOn(Dispatchers.IO)
