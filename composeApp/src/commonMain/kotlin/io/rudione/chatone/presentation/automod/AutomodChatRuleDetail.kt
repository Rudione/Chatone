package io.rudione.chatone.presentation.automod

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.chat_rule_action_ban
import chatone.composeapp.generated.resources.chat_rule_action_delete
import chatone.composeapp.generated.resources.chat_rule_action_timeout
import chatone.composeapp.generated.resources.chat_rule_caps_min_length
import chatone.composeapp.generated.resources.chat_rule_caps_min_length_desc
import chatone.composeapp.generated.resources.chat_rule_caps_percent
import chatone.composeapp.generated.resources.chat_rule_caps_percent_desc
import chatone.composeapp.generated.resources.chat_rule_chars_suffix
import chatone.composeapp.generated.resources.chat_rule_consecutive_numbers
import chatone.composeapp.generated.resources.chat_rule_consecutive_numbers_desc
import chatone.composeapp.generated.resources.chat_rule_delete
import chatone.composeapp.generated.resources.chat_rule_disabled
import chatone.composeapp.generated.resources.chat_rule_duplicate_min
import chatone.composeapp.generated.resources.chat_rule_duplicate_min_desc
import chatone.composeapp.generated.resources.chat_rule_emotes_max
import chatone.composeapp.generated.resources.chat_rule_emotes_max_desc
import chatone.composeapp.generated.resources.chat_rule_enabled
import chatone.composeapp.generated.resources.chat_rule_event_delay
import chatone.composeapp.generated.resources.chat_rule_event_delay_desc
import chatone.composeapp.generated.resources.chat_rule_event_message
import chatone.composeapp.generated.resources.chat_rule_event_message_desc
import chatone.composeapp.generated.resources.chat_rule_event_repeat
import chatone.composeapp.generated.resources.chat_rule_event_repeat_desc
import chatone.composeapp.generated.resources.chat_rule_exempt_mods
import chatone.composeapp.generated.resources.chat_rule_exempt_subs
import chatone.composeapp.generated.resources.chat_rule_exempt_vips
import chatone.composeapp.generated.resources.chat_rule_exemptions_hint
import chatone.composeapp.generated.resources.chat_rule_length_max
import chatone.composeapp.generated.resources.chat_rule_length_max_desc
import chatone.composeapp.generated.resources.chat_rule_links_allow_clips
import chatone.composeapp.generated.resources.chat_rule_links_allow_clips_desc
import chatone.composeapp.generated.resources.chat_rule_links_allowed_sites
import chatone.composeapp.generated.resources.chat_rule_links_allowed_sites_desc
import chatone.composeapp.generated.resources.chat_rule_links_clips_allowed_channels
import chatone.composeapp.generated.resources.chat_rule_links_clips_allowed_channels_desc
import chatone.composeapp.generated.resources.chat_rule_links_clips_same_channel_only
import chatone.composeapp.generated.resources.chat_rule_links_clips_same_channel_only_desc
import chatone.composeapp.generated.resources.chat_rule_links_require_https
import chatone.composeapp.generated.resources.chat_rule_links_require_https_desc
import chatone.composeapp.generated.resources.chat_rule_new_user_account_age
import chatone.composeapp.generated.resources.chat_rule_new_user_account_age_desc
import chatone.composeapp.generated.resources.chat_rule_reply_section
import chatone.composeapp.generated.resources.chat_rule_section_action
import chatone.composeapp.generated.resources.chat_rule_section_config
import chatone.composeapp.generated.resources.chat_rule_section_exemptions
import chatone.composeapp.generated.resources.chat_rule_section_scope
import chatone.composeapp.generated.resources.chat_rule_select_hint
import chatone.composeapp.generated.resources.chat_rule_spam_messages
import chatone.composeapp.generated.resources.chat_rule_spam_messages_desc
import chatone.composeapp.generated.resources.chat_rule_spam_window
import chatone.composeapp.generated.resources.chat_rule_spam_window_desc
import chatone.composeapp.generated.resources.chat_rule_timeout_duration
import chatone.composeapp.generated.resources.chat_rule_type
import chatone.composeapp.generated.resources.chat_rule_type_caps
import chatone.composeapp.generated.resources.chat_rule_type_consecutive_numbers
import chatone.composeapp.generated.resources.chat_rule_type_duplicate
import chatone.composeapp.generated.resources.chat_rule_type_emotes
import chatone.composeapp.generated.resources.chat_rule_type_first_message_greeting
import chatone.composeapp.generated.resources.chat_rule_type_length
import chatone.composeapp.generated.resources.chat_rule_type_links
import chatone.composeapp.generated.resources.chat_rule_type_new_user
import chatone.composeapp.generated.resources.chat_rule_type_raid_welcome
import chatone.composeapp.generated.resources.chat_rule_type_spam
import chatone.composeapp.generated.resources.chat_rule_type_stream_offline
import chatone.composeapp.generated.resources.chat_rule_type_stream_online
import io.rudione.chatone.domain.model.*
import io.rudione.chatone.icons.lucide.ListFilter
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.MessageCircle
import io.rudione.chatone.icons.lucide.Reply
import io.rudione.chatone.icons.lucide.Shield
import io.rudione.chatone.icons.lucide.SlidersHorizontal
import io.rudione.chatone.icons.lucide.Users
import io.rudione.chatone.presentation.components.ChatoneChip
import io.rudione.chatone.presentation.components.ChatoneDurationField
import io.rudione.chatone.presentation.components.ChatoneNumberField
import io.rudione.chatone.presentation.components.ChatoneSegmentedControl
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.theme.ChatoneTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ChatRuleDetailContent(
    rule: ChatRule?,
    currentChannelLogin: String?,
    onBack: (() -> Unit)?,
    onChange: (ChatRule) -> Unit,
    onDelete: (ChatRule) -> Unit
) {
    if (rule == null) {
        EmptyState(icon = Lucide.MessageCircle, title = stringResource(Res.string.chat_rule_select_hint))
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DetailHero(
            icon = chatRuleIcon(rule.type),
            iconText = chatRuleBadgeText(rule.type),
            tint = chatRuleTypeColor(rule.type),
            title = rule.displayLabel,
            subtitle = scopeLabel(rule.scope, rule.channelLogin),
            enabled = rule.enabled,
            stateLabel = stringResource(if (rule.enabled) Res.string.chat_rule_enabled else Res.string.chat_rule_disabled),
            onEnabled = { onChange(rule.copy(enabled = it)) },
            onBack = onBack
        )
        ScopeSection(stringResource(Res.string.chat_rule_section_scope), rule.scope, rule.channelLogin, currentChannelLogin) { scope, channel ->
            onChange(rule.copy(scope = scope, channelLogin = channel))
        }

        DetailSection(stringResource(Res.string.chat_rule_type), Lucide.ListFilter) {
            val types = listOf(
                ChatRuleType.SPAM_RATE to stringResource(Res.string.chat_rule_type_spam),
                ChatRuleType.ALL_CAPS to stringResource(Res.string.chat_rule_type_caps),
                ChatRuleType.LINKS to stringResource(Res.string.chat_rule_type_links),
                ChatRuleType.EMOTE_SPAM to stringResource(Res.string.chat_rule_type_emotes),
                ChatRuleType.NEW_ACCOUNT to stringResource(Res.string.chat_rule_type_new_user),
                ChatRuleType.DUPLICATE_MESSAGE to stringResource(Res.string.chat_rule_type_duplicate),
                ChatRuleType.CONSECUTIVE_NUMBERS to stringResource(Res.string.chat_rule_type_consecutive_numbers),
                ChatRuleType.MESSAGE_LENGTH to stringResource(Res.string.chat_rule_type_length),
                ChatRuleType.STREAM_ONLINE to stringResource(Res.string.chat_rule_type_stream_online),
                ChatRuleType.STREAM_OFFLINE to stringResource(Res.string.chat_rule_type_stream_offline),
                ChatRuleType.FIRST_MESSAGE_GREETING to stringResource(Res.string.chat_rule_type_first_message_greeting),
                ChatRuleType.RAID_WELCOME to stringResource(Res.string.chat_rule_type_raid_welcome)
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                types.chunked(2).forEach { chunk ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        chunk.forEach { (type, label) ->
                            ChatoneChip(
                                label = label,
                                onClick = {
                                    val newAction =
                                        if (type.isEventTrigger) ChatRuleAction.SEND_MESSAGE
                                        else if (rule.action == ChatRuleAction.SEND_MESSAGE) ChatRuleAction.DELETE
                                        else rule.action
                                    onChange(rule.copy(type = type, action = newAction))
                                },
                                selected = rule.type == type,
                                accent = chatRuleTypeColor(type),
                                showCheckWhenSelected = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (chunk.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        DetailSection(stringResource(Res.string.chat_rule_section_config), Lucide.SlidersHorizontal) {
            when (rule.type) {
                ChatRuleType.SPAM_RATE -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Md3NumberField(
                            stringResource(Res.string.chat_rule_spam_messages),
                            rule.spamMaxMessages.toLong(),
                            stringResource(Res.string.chat_rule_spam_messages_desc),
                            Modifier.weight(1f)
                        ) {
                            onChange(rule.copy(spamMaxMessages = it.toInt().coerceIn(1, 100)))
                        }
                        Md3NumberField(
                            stringResource(Res.string.chat_rule_spam_window),
                            rule.spamWindowSeconds.toLong(),
                            stringResource(Res.string.chat_rule_spam_window_desc),
                            Modifier.weight(1f)
                        ) {
                            onChange(rule.copy(spamWindowSeconds = it.toInt().coerceIn(1, 3600)))
                        }
                    }
                }

                ChatRuleType.ALL_CAPS -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Md3NumberField(
                            stringResource(Res.string.chat_rule_caps_percent),
                            rule.capsThresholdPercent.toLong(),
                            stringResource(Res.string.chat_rule_caps_percent_desc),
                            Modifier.weight(1f)
                        ) {
                            onChange(rule.copy(capsThresholdPercent = it.toInt().coerceIn(10, 100)))
                        }
                        Md3NumberField(
                            stringResource(Res.string.chat_rule_caps_min_length),
                            rule.capsMinLength.toLong(),
                            stringResource(Res.string.chat_rule_caps_min_length_desc),
                            Modifier.weight(1f)
                        ) {
                            onChange(rule.copy(capsMinLength = it.toInt().coerceIn(1, 500)))
                        }
                    }
                }

                ChatRuleType.LINKS -> {
                    Md3Toggle(
                        stringResource(Res.string.chat_rule_links_allow_clips),
                        stringResource(Res.string.chat_rule_links_allow_clips_desc),
                        rule.linksAllowClips
                    ) {
                        onChange(rule.copy(linksAllowClips = it))
                    }
                    if (rule.linksAllowClips) {
                        Md3Toggle(
                            stringResource(Res.string.chat_rule_links_clips_same_channel_only),
                            stringResource(Res.string.chat_rule_links_clips_same_channel_only_desc),
                            rule.linksClipsSameChannelOnly
                        ) { onChange(rule.copy(linksClipsSameChannelOnly = it)) }
                        if (rule.linksClipsSameChannelOnly) {
                            var clipChansText by remember(rule.id) {
                                mutableStateOf(rule.linksClipsAllowedChannels.joinToString("\n"))
                            }
                            ChatoneTextField(
                                value = clipChansText,
                                onValueChange = { v ->
                                    clipChansText = v
                                    val chans = v.lines()
                                        .map { it.trim().lowercase().removePrefix("#") }
                                        .filter { it.isNotBlank() }
                                    onChange(rule.copy(linksClipsAllowedChannels = chans))
                                },
                                label = stringResource(Res.string.chat_rule_links_clips_allowed_channels),
                                hint = stringResource(Res.string.chat_rule_links_clips_allowed_channels_desc),
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 6,
                                textStyle = MaterialTheme.typography.bodySmall,
                                singleLine = false
                            )
                        }
                    }
                    Md3Toggle(
                        stringResource(Res.string.chat_rule_links_require_https),
                        stringResource(Res.string.chat_rule_links_require_https_desc),
                        rule.linksRequireHttps
                    ) {
                        onChange(rule.copy(linksRequireHttps = it))
                    }
                    var sitesText by remember(rule.id) {
                        mutableStateOf(rule.linksAllowedSites.joinToString("\n"))
                    }
                    ChatoneTextField(
                        value = sitesText,
                        onValueChange = { v ->
                            sitesText = v
                            val sites =
                                v.lines().map { it.trim().lowercase() }.filter { it.isNotBlank() }
                            onChange(rule.copy(linksAllowedSites = sites))
                        },
                        label = stringResource(Res.string.chat_rule_links_allowed_sites),
                        hint = stringResource(Res.string.chat_rule_links_allowed_sites_desc),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        textStyle = MaterialTheme.typography.bodySmall,
                        singleLine = false
                    )
                }

                ChatRuleType.EMOTE_SPAM -> Md3NumberField(
                    stringResource(Res.string.chat_rule_emotes_max),
                    rule.emoteMaxCount.toLong(),
                    stringResource(Res.string.chat_rule_emotes_max_desc)
                ) {
                    onChange(rule.copy(emoteMaxCount = it.toInt().coerceIn(1, 200)))
                }

                ChatRuleType.NEW_ACCOUNT -> Md3NumberField(
                    stringResource(Res.string.chat_rule_new_user_account_age),
                    rule.newAccountAgeDays.toLong(),
                    stringResource(Res.string.chat_rule_new_user_account_age_desc)
                ) {
                    onChange(rule.copy(newAccountAgeDays = it.toInt().coerceIn(1, 3650)))
                }

                ChatRuleType.DUPLICATE_MESSAGE -> Md3NumberField(
                    stringResource(Res.string.chat_rule_duplicate_min),
                    rule.duplicateMinLength.toLong(),
                    stringResource(Res.string.chat_rule_duplicate_min_desc)
                ) {
                    onChange(rule.copy(duplicateMinLength = it.toInt().coerceIn(1, 500)))
                }

                ChatRuleType.CONSECUTIVE_NUMBERS -> Md3NumberField(
                    stringResource(Res.string.chat_rule_consecutive_numbers),
                    rule.consecutiveNumbersThreshold.toLong(),
                    stringResource(Res.string.chat_rule_consecutive_numbers_desc)
                ) {
                    onChange(rule.copy(consecutiveNumbersThreshold = it.toInt().coerceIn(2, 100)))
                }

                ChatRuleType.MESSAGE_LENGTH -> ChatoneNumberField(
                    value = rule.messageMaxLength,
                    onValueChange = { onChange(rule.copy(messageMaxLength = it)) },
                    label = stringResource(Res.string.chat_rule_length_max),
                    hint = stringResource(Res.string.chat_rule_length_max_desc),
                    range = 1..ChatRule.MAX_MESSAGE_LENGTH,
                    suffix = stringResource(Res.string.chat_rule_chars_suffix),
                    modifier = Modifier.fillMaxWidth()
                )

                ChatRuleType.STREAM_ONLINE,
                ChatRuleType.STREAM_OFFLINE,
                ChatRuleType.FIRST_MESSAGE_GREETING,
                ChatRuleType.RAID_WELCOME -> {
                    ChatoneTextField(
                        value = rule.eventMessage,
                        onValueChange = { onChange(rule.copy(eventMessage = it)) },
                        label = stringResource(Res.string.chat_rule_event_message),
                        hint = stringResource(Res.string.chat_rule_event_message_desc),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodySmall,
                        singleLine = false
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Md3NumberField(
                            stringResource(Res.string.chat_rule_event_repeat),
                            rule.eventRepeat.toLong(),
                            stringResource(Res.string.chat_rule_event_repeat_desc),
                            Modifier.weight(1f)
                        ) {
                            onChange(rule.copy(eventRepeat = it.toInt().coerceIn(1, 10)))
                        }
                        Md3NumberField(
                            stringResource(Res.string.chat_rule_event_delay),
                            rule.eventDelaySeconds.toLong(),
                            stringResource(Res.string.chat_rule_event_delay_desc),
                            Modifier.weight(1f)
                        ) {
                            onChange(rule.copy(eventDelaySeconds = it.toInt().coerceIn(0, 600)))
                        }
                    }
                }
            }
        }

        if (rule.type.supportsReply) {
            DetailSection(stringResource(Res.string.chat_rule_section_action), Lucide.Shield) {
                val extra = ChatoneTheme.extraColors
                ChatoneSegmentedControl(
                    options = listOf(
                        ChatRuleAction.DELETE to stringResource(Res.string.chat_rule_action_delete),
                        ChatRuleAction.TIMEOUT to stringResource(Res.string.chat_rule_action_timeout),
                        ChatRuleAction.BAN to stringResource(Res.string.chat_rule_action_ban)
                    ),
                    selected = rule.action,
                    onSelect = { onChange(rule.copy(action = it)) },
                    fillWidth = true,
                    accentOf = { action ->
                        when (action) {
                            ChatRuleAction.DELETE -> extra.modDelete
                            ChatRuleAction.TIMEOUT -> extra.modTimeout
                            ChatRuleAction.BAN -> extra.modBan
                            ChatRuleAction.SEND_MESSAGE -> null
                        }
                    }
                )
                if (rule.action == ChatRuleAction.TIMEOUT) {
                    ChatoneDurationField(
                        totalSeconds = rule.timeoutSeconds.coerceAtLeast(1),
                        onValueChange = { onChange(rule.copy(timeoutSeconds = it)) },
                        label = stringResource(Res.string.chat_rule_timeout_duration),
                        maxSeconds = ModActionButton.MAX_TIMEOUT_SECONDS,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            DetailSection(stringResource(Res.string.chat_rule_reply_section), Lucide.Reply) {
                ChatRuleReplySection(rule = rule, onChange = onChange)
            }
        }

        DetailSection(stringResource(Res.string.chat_rule_section_exemptions), Lucide.Users) {
            ExemptionChips(
                rule.exemptMods, rule.exemptVips, rule.exemptSubs,
                stringResource(Res.string.chat_rule_exempt_mods), stringResource(Res.string.chat_rule_exempt_vips), stringResource(Res.string.chat_rule_exempt_subs),
                { onChange(rule.copy(exemptMods = it)) },
                { onChange(rule.copy(exemptVips = it)) },
                { onChange(rule.copy(exemptSubs = it)) }
            )
            Text(
                stringResource(Res.string.chat_rule_exemptions_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        DeleteRuleButton(stringResource(Res.string.chat_rule_delete)) { onDelete(rule) }
    }
}
