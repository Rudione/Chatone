package io.rudione.chatone.presentation.automod

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.automod_case_sensitive
import chatone.composeapp.generated.resources.automod_case_sensitive_desc
import chatone.composeapp.generated.resources.automod_case_sensitive_guide
import chatone.composeapp.generated.resources.automod_delete_rule
import chatone.composeapp.generated.resources.automod_exempt_mods
import chatone.composeapp.generated.resources.automod_exempt_subs
import chatone.composeapp.generated.resources.automod_exempt_vips
import chatone.composeapp.generated.resources.automod_ignore_links
import chatone.composeapp.generated.resources.automod_ignore_links_desc
import chatone.composeapp.generated.resources.automod_ignore_links_guide
import chatone.composeapp.generated.resources.automod_note_label
import chatone.composeapp.generated.resources.automod_note_placeholder
import chatone.composeapp.generated.resources.automod_pattern_placeholder
import chatone.composeapp.generated.resources.automod_regex_desc
import chatone.composeapp.generated.resources.automod_regex_guide
import chatone.composeapp.generated.resources.automod_regular_expression
import chatone.composeapp.generated.resources.automod_rule_active
import chatone.composeapp.generated.resources.automod_rule_disabled
import chatone.composeapp.generated.resources.automod_section_action
import chatone.composeapp.generated.resources.automod_section_exemptions
import chatone.composeapp.generated.resources.automod_section_frequency
import chatone.composeapp.generated.resources.automod_section_matching
import chatone.composeapp.generated.resources.automod_section_note
import chatone.composeapp.generated.resources.automod_section_pattern
import chatone.composeapp.generated.resources.automod_section_scope
import chatone.composeapp.generated.resources.automod_select_rule_hint
import chatone.composeapp.generated.resources.automod_timeout_ms
import chatone.composeapp.generated.resources.automod_trigger_threshold
import chatone.composeapp.generated.resources.automod_trigger_threshold_desc
import chatone.composeapp.generated.resources.automod_whole_word_desc
import chatone.composeapp.generated.resources.automod_whole_word_guide
import chatone.composeapp.generated.resources.automod_whole_word_only
import chatone.composeapp.generated.resources.automod_window_ms
import chatone.composeapp.generated.resources.automod_word_or_phrase
import chatone.composeapp.generated.resources.chat_rule_action_ban
import chatone.composeapp.generated.resources.chat_rule_action_delete
import chatone.composeapp.generated.resources.chat_rule_action_timeout
import io.rudione.chatone.domain.model.*
import io.rudione.chatone.icons.lucide.Activity
import io.rudione.chatone.icons.lucide.Hash
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.NotebookPen
import io.rudione.chatone.icons.lucide.Shield
import io.rudione.chatone.icons.lucide.SlidersHorizontal
import io.rudione.chatone.icons.lucide.Users
import io.rudione.chatone.presentation.components.ChatoneDurationField
import io.rudione.chatone.presentation.components.ChatoneSegmentedControl
import io.rudione.chatone.presentation.components.DurationUnit
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.theme.ChatoneTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WordDetailContent(
    rule: AutomodRule?,
    currentChannelLogin: String?,
    onBack: (() -> Unit)?,
    onChange: (AutomodRule) -> Unit,
    onDelete: (AutomodRule) -> Unit
) {
    if (rule == null) {
        EmptyState(icon = Lucide.Shield, title = stringResource(Res.string.automod_select_rule_hint))
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DetailHero(
            icon = Lucide.Hash,
            iconText = null,
            tint = wordActionTint(rule.action),
            title = rule.displayLabel.ifEmpty { stringResource(Res.string.automod_word_or_phrase) },
            subtitle = scopeLabel(rule.scope, rule.channelLogin),
            enabled = rule.enabled,
            stateLabel = stringResource(if (rule.enabled) Res.string.automod_rule_active else Res.string.automod_rule_disabled),
            onEnabled = { onChange(rule.copy(enabled = it)) },
            onBack = onBack
        )
        ScopeSection(stringResource(Res.string.automod_section_scope), rule.scope, rule.channelLogin, currentChannelLogin) { scope, channel ->
            onChange(rule.copy(scope = scope, channelLogin = channel))
        }

        DetailSection(stringResource(Res.string.automod_section_pattern), Lucide.Hash) {
            Md3TextField(
                stringResource(Res.string.automod_word_or_phrase),
                rule.pattern,
                stringResource(Res.string.automod_pattern_placeholder)
            ) { onChange(rule.copy(pattern = it)) }
            AlternatesEditor(rule.alternates) { onChange(rule.copy(alternates = it)) }
        }

        DetailSection(stringResource(Res.string.automod_section_matching), Lucide.SlidersHorizontal) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Md3Toggle(
                    stringResource(Res.string.automod_case_sensitive),
                    stringResource(Res.string.automod_case_sensitive_desc),
                    rule.caseSensitive,
                    Modifier.weight(1f),
                    guide = stringResource(Res.string.automod_case_sensitive_guide)
                ) { onChange(rule.copy(caseSensitive = it)) }
                Md3Toggle(
                    stringResource(Res.string.automod_whole_word_only),
                    stringResource(Res.string.automod_whole_word_desc),
                    rule.wholeWord,
                    Modifier.weight(1f),
                    guide = stringResource(Res.string.automod_whole_word_guide)
                ) { onChange(rule.copy(wholeWord = it)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Md3Toggle(
                    stringResource(Res.string.automod_regular_expression),
                    stringResource(Res.string.automod_regex_desc),
                    rule.isRegex,
                    Modifier.weight(1f),
                    guide = stringResource(Res.string.automod_regex_guide)
                ) { onChange(rule.copy(isRegex = it)) }
                Md3Toggle(
                    stringResource(Res.string.automod_ignore_links),
                    stringResource(Res.string.automod_ignore_links_desc),
                    rule.ignoreLinks,
                    Modifier.weight(1f),
                    guide = stringResource(Res.string.automod_ignore_links_guide)
                ) { onChange(rule.copy(ignoreLinks = it)) }
            }
        }

        DetailSection(stringResource(Res.string.automod_section_action), Lucide.Shield) {
            val extra = ChatoneTheme.extraColors
            ChatoneSegmentedControl(
                options = listOf(
                    AutomodAction.DELETE to stringResource(Res.string.chat_rule_action_delete),
                    AutomodAction.TIMEOUT to stringResource(Res.string.chat_rule_action_timeout),
                    AutomodAction.BAN to stringResource(Res.string.chat_rule_action_ban)
                ),
                selected = rule.action,
                onSelect = { onChange(rule.copy(action = it)) },
                fillWidth = true,
                accentOf = { action ->
                    when (action) {
                        AutomodAction.DELETE -> extra.modDelete
                        AutomodAction.TIMEOUT -> extra.modTimeout
                        AutomodAction.BAN -> extra.modBan
                    }
                }
            )
            if (rule.action == AutomodAction.TIMEOUT) {
                ChatoneDurationField(
                    totalSeconds = (rule.timeoutMs / 1000L).toInt().coerceAtLeast(1),
                    onValueChange = { onChange(rule.copy(timeoutMs = it * 1000L)) },
                    label = stringResource(Res.string.automod_timeout_ms),
                    maxSeconds = ModActionButton.MAX_TIMEOUT_SECONDS,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        DetailSection(stringResource(Res.string.automod_section_frequency), Lucide.Activity) {
            Md3NumberField(
                stringResource(Res.string.automod_trigger_threshold),
                rule.frequencyThreshold.toLong(),
                stringResource(Res.string.automod_trigger_threshold_desc)
            ) {
                onChange(rule.copy(frequencyThreshold = it.toInt().coerceIn(0, 999)))
            }
            if (rule.frequencyThreshold > 0) {
                ChatoneDurationField(
                    totalSeconds = (rule.frequencyWindowMs / 1000L).toInt().coerceAtLeast(1),
                    onValueChange = { onChange(rule.copy(frequencyWindowMs = it * 1000L)) },
                    label = stringResource(Res.string.automod_window_ms),
                    units = listOf(DurationUnit.SECONDS, DurationUnit.MINUTES, DurationUnit.HOURS),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        DetailSection(stringResource(Res.string.automod_section_exemptions), Lucide.Users) {
            ExemptionChips(
                rule.exemptMods, rule.exemptVips, rule.exemptSubs,
                stringResource(Res.string.automod_exempt_mods), stringResource(Res.string.automod_exempt_vips), stringResource(Res.string.automod_exempt_subs),
                { onChange(rule.copy(exemptMods = it)) },
                { onChange(rule.copy(exemptVips = it)) },
                { onChange(rule.copy(exemptSubs = it)) }
            )
        }

        DetailSection(stringResource(Res.string.automod_section_note), Lucide.NotebookPen) {
            Md3TextField(
                stringResource(Res.string.automod_note_label),
                rule.note,
                stringResource(Res.string.automod_note_placeholder),
                multiline = true
            ) { onChange(rule.copy(note = it)) }
        }

        DeleteRuleButton(stringResource(Res.string.automod_delete_rule)) { onDelete(rule) }
    }
}
