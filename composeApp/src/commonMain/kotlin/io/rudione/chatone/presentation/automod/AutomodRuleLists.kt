package io.rudione.chatone.presentation.automod

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.automod_add_rule
import chatone.composeapp.generated.resources.automod_no_rules
import chatone.composeapp.generated.resources.automod_no_rules_hint
import chatone.composeapp.generated.resources.automod_rule_summary_alternates
import chatone.composeapp.generated.resources.automod_rule_summary_seconds
import chatone.composeapp.generated.resources.automod_search_placeholder
import chatone.composeapp.generated.resources.chat_rule_action_ban
import chatone.composeapp.generated.resources.chat_rule_action_delete
import chatone.composeapp.generated.resources.chat_rule_action_send_message
import chatone.composeapp.generated.resources.chat_rule_action_timeout
import chatone.composeapp.generated.resources.chat_rule_no_rules
import chatone.composeapp.generated.resources.chat_rule_no_rules_hint
import chatone.composeapp.generated.resources.ui_add
import io.rudione.chatone.data.repository.AutomodRepository
import io.rudione.chatone.domain.model.*
import io.rudione.chatone.icons.lucide.Hash
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.MessageCircle
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.icons.lucide.Search
import io.rudione.chatone.icons.lucide.Shield
import io.rudione.chatone.presentation.components.ChatoneSwitch
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.components.workspace.QuickChip
import io.rudione.chatone.presentation.components.workspace.SelectableCard
import io.rudione.chatone.util.automod.AutomodImportExport
import kotlin.time.Clock
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WordListPane(
    rules: List<AutomodRule>,
    repository: AutomodRepository,
    currentChannelLogin: String?,
    wide: Boolean,
    selectedId: String?,
    onSelectId: (String?) -> Unit
) {
    var filter by remember { mutableStateOf(AutomodFilter.ALL) }
    var query by remember { mutableStateOf("") }
    val filtered = remember(rules, filter, query) {
        val needle = query.trim()
        rules.filter { rule ->
            filter.accepts(rule.scope) && (needle.isEmpty() ||
                rule.pattern.contains(needle, true) ||
                rule.alternates.any { it.contains(needle, true) } ||
                rule.channelLogin?.contains(needle, true) == true ||
                rule.note.contains(needle, true))
        }
    }
    LaunchedEffect(filtered, wide) {
        if (wide && (selectedId == null || filtered.none { it.id == selectedId })) onSelectId(filtered.firstOrNull()?.id)
    }
    val addRule = {
        val local = filter == AutomodFilter.LOCAL
        val fresh = AutomodRule(
            id = AutomodImportExport.newId(),
            scope = if (local) AutomodScope.LOCAL else AutomodScope.GLOBAL,
            channelLogin = if (local) currentChannelLogin?.lowercase() else null,
            pattern = "",
            action = AutomodAction.DELETE,
            enabled = true
        )
        repository.upsert(fresh)
        onSelectId(fresh.id)
    }
    val opened = if (wide) null else rules.firstOrNull { it.id == selectedId }
    ListOrDetail(opened?.id) { id ->
        if (id != null) {
            WordDetailContent(
                rule = rules.firstOrNull { it.id == id },
                currentChannelLogin = currentChannelLogin,
                onBack = { onSelectId(null) },
                onChange = { repository.upsert(it) },
                onDelete = { repository.delete(it.id); onSelectId(null) }
            )
            return@ListOrDetail
        }
        Column(Modifier.fillMaxSize()) {
            RuleListToolbar(filter, { filter = it }, query, { query = it }, addRule)
            if (filtered.isEmpty()) {
                EmptyState(
                    icon = Lucide.Shield,
                    title = stringResource(Res.string.automod_no_rules),
                    hint = stringResource(Res.string.automod_no_rules_hint),
                    action = stringResource(Res.string.automod_add_rule) to addRule
                )
            } else {
                RuleList(filtered, key = { it.id }) { rule ->
                    SelectableCard(
                        selected = wide && rule.id == selectedId,
                        fresh = false,
                        onClick = { onSelectId(rule.id) },
                        modifier = Modifier.animateItem()
                    ) {
                        RuleRow(
                            icon = Lucide.Hash,
                            iconText = null,
                            tint = wordActionTint(rule.action),
                            title = rule.displayLabel.ifEmpty { "—" },
                            scope = rule.scope,
                            channelLogin = rule.channelLogin,
                            summary = wordRuleSummary(rule),
                            enabled = rule.enabled,
                            onToggle = { repository.setEnabled(rule.id, !rule.enabled) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatRuleListPane(
    rules: List<ChatRule>,
    repository: AutomodRepository,
    currentChannelLogin: String?,
    wide: Boolean,
    selectedId: String?,
    onSelectId: (String?) -> Unit
) {
    var filter by remember { mutableStateOf(AutomodFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var channelFilter by remember { mutableStateOf<String?>(null) }
    val knownChannels = remember(rules) {
        rules.mapNotNull { it.channelLogin?.takeIf { c -> c.isNotBlank() }?.lowercase() }.distinct().sorted()
    }
    val filtered = remember(rules, filter, query, channelFilter) {
        val needle = query.trim()
        rules.filter { rule ->
            val channelMatches = channelFilter?.let { rule.scope == AutomodScope.LOCAL && rule.channelLogin.equals(it, ignoreCase = true) } ?: true
            filter.accepts(rule.scope) && channelMatches && (needle.isEmpty() ||
                rule.displayLabel.contains(needle, true) ||
                rule.eventMessage.contains(needle, true) ||
                rule.channelLogin?.contains(needle, true) == true ||
                rule.type.name.contains(needle, true) ||
                rule.action.name.contains(needle, true))
        }
    }
    LaunchedEffect(filtered, wide) {
        if (wide && (selectedId == null || filtered.none { it.id == selectedId })) onSelectId(filtered.firstOrNull()?.id)
    }
    val addRule = {
        val local = filter == AutomodFilter.LOCAL
        val fresh = ChatRule(
            id = AutomodImportExport.newId(),
            type = ChatRuleType.SPAM_RATE,
            scope = if (local) AutomodScope.LOCAL else AutomodScope.GLOBAL,
            channelLogin = if (local) currentChannelLogin?.lowercase() else null,
            createdAt = Clock.System.now().toEpochMilliseconds()
        )
        repository.upsertChatRule(fresh)
        onSelectId(fresh.id)
    }
    val opened = if (wide) null else filtered.firstOrNull { it.id == selectedId }
    ListOrDetail(opened?.id) { id ->
        if (id != null) {
            ChatRuleDetailContent(
                rule = rules.firstOrNull { it.id == id },
                currentChannelLogin = currentChannelLogin,
                onBack = { onSelectId(null) },
                onChange = { repository.upsertChatRule(it) },
                onDelete = { repository.deleteChatRule(it.id); onSelectId(null) }
            )
            return@ListOrDetail
        }
        Column(Modifier.fillMaxSize()) {
            RuleListToolbar(filter, { filter = it }, query, { query = it }, addRule) {
                if (knownChannels.isNotEmpty()) {
                    Box(Modifier.padding(horizontal = 2.dp).size(width = 1.dp, height = 18.dp).background(MaterialTheme.colorScheme.outlineVariant))
                    knownChannels.forEach { channel ->
                        QuickChip("#$channel", selected = channelFilter == channel) {
                            channelFilter = if (channelFilter == channel) null else channel
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                EmptyState(
                    icon = Lucide.MessageCircle,
                    title = stringResource(Res.string.chat_rule_no_rules),
                    hint = stringResource(Res.string.chat_rule_no_rules_hint),
                    action = stringResource(Res.string.automod_add_rule) to addRule
                )
            } else {
                RuleList(filtered, key = { it.id }) { rule ->
                    SelectableCard(
                        selected = wide && rule.id == selectedId,
                        fresh = false,
                        onClick = { onSelectId(rule.id) },
                        modifier = Modifier.animateItem()
                    ) {
                        RuleRow(
                            icon = chatRuleIcon(rule.type),
                            iconText = chatRuleBadgeText(rule.type),
                            tint = chatRuleTypeColor(rule.type),
                            title = rule.displayLabel,
                            scope = rule.scope,
                            channelLogin = rule.channelLogin,
                            summary = chatRuleSummary(rule),
                            enabled = rule.enabled,
                            onToggle = { repository.setChatRuleEnabled(rule.id, !rule.enabled) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListOrDetail(openedId: String?, content: @Composable (String?) -> Unit) {
    AnimatedContent(
        targetState = openedId,
        transitionSpec = {
            val forward = targetState != null
            (slideInHorizontally(tween(260)) { if (forward) it / 6 else -it / 6 } + fadeIn(tween(220))) togetherWith
                (slideOutHorizontally(tween(220)) { if (forward) -it / 8 else it / 8 } + fadeOut(tween(160)))
        },
        label = "automodListOrDetail",
        modifier = Modifier.fillMaxSize()
    ) { id -> content(id) }
}

@Composable
private fun <T> RuleList(items: List<T>, key: (T) -> Any, row: @Composable LazyItemScope.(T) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(items, key = key, contentType = { "rule" }) { item -> row(item) }
    }
}

@Composable
private fun RuleListToolbar(
    filter: AutomodFilter,
    onFilter: (AutomodFilter) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    onAdd: () -> Unit,
    extra: @Composable RowScope.() -> Unit = {}
) {
    Column(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChatoneTextField(
                value = query,
                onValueChange = onQuery,
                placeholder = stringResource(Res.string.automod_search_placeholder),
                modifier = Modifier.weight(1f),
                singleLine = true,
                leading = { Icon(Lucide.Search, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            )
            AutomodActionButton(icon = Lucide.Plus, contentDescription = stringResource(Res.string.ui_add), onClick = onAdd, buttonSize = 36.dp)
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutomodFilter.entries.forEach { option ->
                QuickChip(option.label(), selected = filter == option) { onFilter(option) }
            }
            extra()
        }
    }
}

@Composable
private fun RuleRow(
    icon: ImageVector?,
    iconText: String?,
    tint: Color,
    title: String,
    scope: AutomodScope,
    channelLogin: String?,
    summary: String,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val fade = animateFloatAsState(if (enabled) 1f else 0.5f, tween(180), label = "ruleFade")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        RuleBadge(icon, iconText, tint, 34.dp, Modifier.graphicsLayer { alpha = fade.value })
        Column(Modifier.weight(1f).graphicsLayer { alpha = fade.value }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ScopeTag(scope, channelLogin)
                Text(
                    summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        ChatoneSwitch(checked = enabled, onCheckedChange = { onToggle() }, modifier = Modifier.scale(0.78f))
    }
}

@Composable
private fun wordRuleSummary(rule: AutomodRule): String {
    val action = stringResource(
        when (rule.action) {
            AutomodAction.DELETE -> Res.string.chat_rule_action_delete
            AutomodAction.TIMEOUT -> Res.string.chat_rule_action_timeout
            AutomodAction.BAN -> Res.string.chat_rule_action_ban
        }
    )
    val timeout = stringResource(Res.string.automod_rule_summary_seconds, rule.timeoutMs / 1000)
    val alternates = stringResource(Res.string.automod_rule_summary_alternates, rule.alternates.size)
    return buildString {
        append(action)
        if (rule.action == AutomodAction.TIMEOUT) append(" · ").append(timeout)
        if (rule.alternates.isNotEmpty()) append(" · ").append(alternates)
    }
}

@Composable
private fun chatRuleSummary(rule: ChatRule): String {
    val action = stringResource(
        when (rule.action) {
            ChatRuleAction.DELETE -> Res.string.chat_rule_action_delete
            ChatRuleAction.TIMEOUT -> Res.string.chat_rule_action_timeout
            ChatRuleAction.BAN -> Res.string.chat_rule_action_ban
            ChatRuleAction.SEND_MESSAGE -> Res.string.chat_rule_action_send_message
        }
    )
    val timeout = stringResource(Res.string.automod_rule_summary_seconds, rule.timeoutSeconds)
    return if (rule.action == ChatRuleAction.TIMEOUT) "$action · $timeout" else action
}
