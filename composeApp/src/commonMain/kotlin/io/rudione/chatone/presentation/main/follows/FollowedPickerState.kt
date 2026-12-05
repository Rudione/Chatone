package io.rudione.chatone.presentation.main.follows

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.rudione.chatone.domain.follow.FollowedChannel
import io.rudione.chatone.domain.follow.FollowedChannelOrder
import io.rudione.chatone.domain.follow.FollowedChannelsResult
import io.rudione.chatone.domain.follow.FollowedChannelsSources
import io.rudione.chatone.domain.model.PlatformId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

enum class FollowedPickerStatus { Loading, Ready, SignedOut, Failed, Unavailable }

@Stable
class FollowedPickerState internal constructor(
    private val sources: FollowedChannelsSources,
    private val scope: CoroutineScope,
    private val unavailable: Set<String>
) {
    var platform by mutableStateOf(PlatformId.Twitch)
        private set
    var status by mutableStateOf(FollowedPickerStatus.Loading)
        private set
    var query by mutableStateOf("")
        private set

    private val loaded = mutableStateMapOf<PlatformId, List<FollowedChannel>>()
    private val selection = mutableStateListOf<String>()
    private var job: Job? = null

    val channels: List<FollowedChannel> by derivedStateOf { loaded[platform].orEmpty() }
    val visible: List<FollowedChannel> by derivedStateOf { FollowedChannelOrder.filter(channels, query) }
    val selectedCount: Int get() = selection.size
    val hasLiveToPick: Boolean by derivedStateOf {
        channels.any { it.isLive && it.login !in unavailable && it.login !in selection }
    }

    fun isOpen(login: String): Boolean = login in unavailable

    fun isSelected(login: String): Boolean = login in selection

    fun selectPlatform(id: PlatformId) {
        if (id == platform) return
        job?.cancel()
        platform = id
        load()
    }

    fun load(force: Boolean = false) {
        val target = platform
        val source = sources[target]
        if (source == null) {
            job?.cancel()
            status = FollowedPickerStatus.Unavailable
            return
        }
        if (job?.isActive == true) return
        if (loaded[target].isNullOrEmpty() || force) status = FollowedPickerStatus.Loading
        job = scope.launch {
            val result = source.followedChannels(forceRefresh = force)
            if (target != platform) return@launch
            status = when (result) {
                is FollowedChannelsResult.Loaded -> {
                    loaded[target] = result.channels
                    val known = loaded.values.flatten()
                    selection.retainAll { login -> known.any { it.login == login } }
                    FollowedPickerStatus.Ready
                }
                FollowedChannelsResult.SignedOut -> FollowedPickerStatus.SignedOut
                FollowedChannelsResult.Failed -> FollowedPickerStatus.Failed
            }
        }
    }

    fun updateQuery(value: String) {
        query = value.take(MAX_QUERY)
    }

    fun toggle(login: String) {
        if (login in unavailable) return
        if (!selection.remove(login)) selection += login
    }

    fun pickLive() {
        channels.filter { it.isLive && it.login !in unavailable && it.login !in selection }
            .forEach { selection += it.login }
    }

    fun clear() = selection.clear()

    fun picked(): List<FollowedChannel> {
        val all = loaded.values.flatten()
        return selection.mapNotNull { login -> all.firstOrNull { it.login == login } }
    }

    private companion object {
        const val MAX_QUERY = 50
    }
}

@Composable
fun rememberFollowedPickerState(openLogins: Set<String>): FollowedPickerState {
    val sources: FollowedChannelsSources = koinInject()
    val scope = rememberCoroutineScope()
    return remember(sources) { FollowedPickerState(sources, scope, openLogins) }
}
