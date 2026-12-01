package io.rudione.chatone.presentation.main.components.sidebar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.presentation.main.MainState

internal fun mixesPlatforms(logins: Sequence<String>): Boolean =
    logins.map { ChannelRef.platformOfKey(it) }.distinct().take(2).count() > 1

@Composable
internal fun rememberMixesPlatforms(state: MainState): Boolean =
    remember(state.unfolderedChannels, state.folders, state.openChannels) {
        mixesPlatforms(
            state.unfolderedChannels.asSequence().map { it.login } +
                state.folders.asSequence().flatMap { it.channels }.map { it.login } +
                state.openChannels.asSequence().map { it.login }
        )
    }
