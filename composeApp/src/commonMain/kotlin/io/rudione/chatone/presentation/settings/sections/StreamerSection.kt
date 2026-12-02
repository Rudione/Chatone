package io.rudione.chatone.presentation.settings.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.streamer_group_chat
import chatone.composeapp.generated.resources.streamer_group_extra
import chatone.composeapp.generated.resources.streamer_group_hide
import chatone.composeapp.generated.resources.streamer_group_quiet
import chatone.composeapp.generated.resources.streamer_item_avatars
import chatone.composeapp.generated.resources.streamer_item_held
import chatone.composeapp.generated.resources.streamer_item_held_help
import chatone.composeapp.generated.resources.streamer_item_links
import chatone.composeapp.generated.resources.streamer_item_links_help
import chatone.composeapp.generated.resources.streamer_item_mention_sound
import chatone.composeapp.generated.resources.streamer_item_mod_notices
import chatone.composeapp.generated.resources.streamer_item_mod_notices_help
import chatone.composeapp.generated.resources.streamer_item_popups
import chatone.composeapp.generated.resources.streamer_item_popups_help
import chatone.composeapp.generated.resources.streamer_item_thumbs
import chatone.composeapp.generated.resources.streamer_item_tokens
import chatone.composeapp.generated.resources.streamer_item_updates
import chatone.composeapp.generated.resources.streamer_item_updates_help
import chatone.composeapp.generated.resources.streamer_item_whispers
import chatone.composeapp.generated.resources.streamer_item_whispers_help
import io.rudione.chatone.data.repository.StreamerModeController
import io.rudione.chatone.domain.streamer.StreamerModeOptions
import io.rudione.chatone.presentation.components.rows.RowDivider
import io.rudione.chatone.presentation.components.rows.SwitchRow
import io.rudione.chatone.presentation.settings.components.SettingsGroup
import io.rudione.chatone.presentation.settings.components.SettingsPair
import io.rudione.chatone.presentation.settings.components.StreamerModeCard
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun StreamerContent(controller: StreamerModeController = koinInject()) {
    val state by controller.state.collectAsState()
    val options = state.options
    val set: (StreamerModeOptions.() -> StreamerModeOptions) -> Unit = { change -> controller.setOptions { it.change() } }
    StreamerModeCard(controller = controller)
    SettingsPair(
        first = {
            OptionGroup(Res.string.streamer_group_hide) {
                Option(Res.string.streamer_item_tokens, null, options.hideTokens) { set { copy(hideTokens = it) } }
                RowDivider()
                Option(Res.string.streamer_item_links, Res.string.streamer_item_links_help, options.blurLinkPreviews) { set { copy(blurLinkPreviews = it) } }
                RowDivider()
                Option(Res.string.streamer_item_thumbs, null, options.hideThumbnails) { set { copy(hideThumbnails = it) } }
                RowDivider()
                Option(Res.string.streamer_item_avatars, null, options.hideAvatars) { set { copy(hideAvatars = it) } }
                RowDivider()
                Option(Res.string.streamer_item_held, Res.string.streamer_item_held_help, options.hideHeldMessages) { set { copy(hideHeldMessages = it) } }
            }
        },
        second = {
            Column {
                OptionGroup(Res.string.streamer_group_chat) {
                    Option(Res.string.streamer_item_mod_notices, Res.string.streamer_item_mod_notices_help, options.hideModerationNotices) {
                        set { copy(hideModerationNotices = it) }
                    }
                    RowDivider()
                    Option(Res.string.streamer_item_whispers, Res.string.streamer_item_whispers_help, options.hidePrivateMessages) {
                        set { copy(hidePrivateMessages = it) }
                    }
                }
                OptionGroup(Res.string.streamer_group_quiet) {
                    Option(Res.string.streamer_item_mention_sound, null, options.muteMentionSounds) { set { copy(muteMentionSounds = it) } }
                    RowDivider()
                    Option(Res.string.streamer_item_popups, Res.string.streamer_item_popups_help, options.suppressNotifications) {
                        set { copy(suppressNotifications = it) }
                    }
                }
                OptionGroup(Res.string.streamer_group_extra) {
                    Option(Res.string.streamer_item_updates, Res.string.streamer_item_updates_help, options.showStreamUpdates) {
                        set { copy(showStreamUpdates = it) }
                    }
                }
            }
        }
    )
}

@Composable
private fun OptionGroup(title: StringResource, content: @Composable () -> Unit) {
    SettingsGroup(stringResource(title)) { content() }
}

@Composable
private fun Option(title: StringResource, help: StringResource?, checked: Boolean, onChange: (Boolean) -> Unit) {
    SwitchRow(
        title = stringResource(title),
        subtitle = help?.let { stringResource(it) },
        checked = checked,
        onCheckedChange = onChange
    )
}
