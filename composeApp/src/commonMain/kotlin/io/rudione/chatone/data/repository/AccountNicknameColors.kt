package io.rudione.chatone.data.repository

import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.util.Result
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AccountNicknameColors(
    private val auth: AuthRepository,
    private val api: TwitchApiClient,
    private val scope: CoroutineScope
) {
    private val _colors = MutableStateFlow<Map<String, String>>(emptyMap())
    val colors: StateFlow<Map<String, String>> = _colors.asStateFlow()

    private val lock = SynchronizedObject()
    private val requested = HashSet<String>()

    fun request(ref: AccountRef) {
        if (ref.platform != PlatformId.Twitch) return
        if (!synchronized(lock) { requested.add(ref.key) }) return
        scope.launch {
            val token = auth.getAccountById(ref.userId)?.accessToken?.takeIf { it.isNotBlank() }
            val color = token?.let { (api.getUserChatColor(it, ref.userId) as? Result.Success)?.data }?.takeIf { it.isNotBlank() }
            if (color == null) {
                synchronized(lock) { requested.remove(ref.key) }
                return@launch
            }
            _colors.update { it + (ref.key to color) }
        }
    }
}
