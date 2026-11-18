package io.rudione.chatone.presentation.automod

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.automod_export_csv
import chatone.composeapp.generated.resources.automod_export_json
import chatone.composeapp.generated.resources.automod_export_xlsx
import chatone.composeapp.generated.resources.automod_import
import chatone.composeapp.generated.resources.automod_install_starter
import chatone.composeapp.generated.resources.automod_local_title
import chatone.composeapp.generated.resources.automod_rules_summary
import chatone.composeapp.generated.resources.automod_tab_chat_rules
import chatone.composeapp.generated.resources.automod_tab_words
import chatone.composeapp.generated.resources.ui_options
import io.rudione.chatone.data.repository.AutomodRepository
import io.rudione.chatone.domain.model.*
import io.rudione.chatone.icons.lucide.Download
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.ChatoneDropdownMenu
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabs
import io.rudione.chatone.presentation.components.workspace.HeaderGlow
import io.rudione.chatone.presentation.components.workspace.WorkspaceHeader
import io.rudione.chatone.util.automod.AutomodImportExport
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

internal enum class AutomodFilter { ALL, GLOBAL, LOCAL }

internal enum class AutomodTab { WORDS, CHAT_RULES }

private enum class ExportFormat(val fileName: String) {
    JSON("automod-rules.json"),
    XLSX("automod-rules.xlsx"),
    CSV("automod-rules.csv");

    fun render(words: List<AutomodRule>, chats: List<ChatRule>): String = when (this) {
        JSON -> AutomodImportExport.toJson(words, chats)
        XLSX -> AutomodImportExport.toXlsx(words, chats)
        CSV -> AutomodImportExport.toCsv(words, chats)
    }
}

private data class DetailKey(val tab: AutomodTab, val id: String?)

private val WIDE_LAYOUT_MIN_WIDTH = 640.dp
private val LEFT_PANE_MIN_WIDTH = 280.dp
private val LEFT_PANE_DEFAULT_WIDTH = 340.dp
private val DETAIL_PANE_MIN_WIDTH = 320.dp
private val DETAIL_CORNER = 20.dp

@Composable
fun AutomodScreen(
    currentChannelLogin: String?,
    onClose: () -> Unit,
    onExport: (fileName: String, content: String) -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
    repository: AutomodRepository = koinInject()
) {
    var activeTab by remember { mutableStateOf(AutomodTab.WORDS) }
    val wordRules by repository.rules.collectAsState()
    val chatRules by repository.chatRules.collectAsState()
    var wordSelectedId by remember { mutableStateOf<String?>(null) }
    var chatSelectedId by remember { mutableStateOf<String?>(null) }
    val total = wordRules.size + chatRules.size
    val active = wordRules.count { it.enabled } + chatRules.count { it.enabled }

    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val wide = maxWidth >= WIDE_LAYOUT_MIN_WIDTH
        HeaderGlow(pulseKey = active, modifier = Modifier.fillMaxWidth().height(180.dp))
        Column(Modifier.fillMaxSize()) {
            WorkspaceHeader(
                title = stringResource(Res.string.automod_local_title),
                subtitle = listOfNotNull(
                    currentChannelLogin?.takeIf { it.isNotBlank() }?.let { "#$it" },
                    pluralStringResource(Res.plurals.automod_rules_summary, total, total)
                ).joinToString(" · "),
                liveKey = active,
                onClose = onClose,
                actions = {
                    AutomodMenu(
                        onImport = onImport,
                        onExport = { format -> onExport(format.fileName, format.render(wordRules, chatRules)) },
                        onInstallDefaults = {
                            AutomodImportExport.defaultWordStarterPack().forEach { repository.upsert(it) }
                            AutomodImportExport.defaultChatStarterPack().forEach { repository.upsertChatRule(it) }
                        }
                    )
                }
            )
            val listPane: @Composable (Modifier) -> Unit = { paneModifier ->
                Column(paneModifier) {
                    ExpressiveTabs(
                        tabs = AutomodTab.entries,
                        selected = activeTab,
                        onSelect = { activeTab = it },
                        label = { stringResource(if (it == AutomodTab.WORDS) Res.string.automod_tab_words else Res.string.automod_tab_chat_rules) },
                        badge = { if (it == AutomodTab.WORDS) wordRules.size else chatRules.size },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (activeTab) {
                            AutomodTab.WORDS -> WordListPane(wordRules, repository, currentChannelLogin, wide, wordSelectedId) { wordSelectedId = it }
                            AutomodTab.CHAT_RULES -> ChatRuleListPane(chatRules, repository, currentChannelLogin, wide, chatSelectedId) { chatSelectedId = it }
                        }
                    }
                }
            }
            if (!wide) {
                listPane(Modifier.fillMaxSize())
                return@Column
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val maxLeft = (maxWidth - DETAIL_PANE_MIN_WIDTH - DividerHitWidth).coerceAtLeast(LEFT_PANE_MIN_WIDTH)
                var leftWidth by remember { mutableStateOf(LEFT_PANE_DEFAULT_WIDTH) }
                val paneWidth = leftWidth.coerceIn(LEFT_PANE_MIN_WIDTH, maxLeft)
                Row(Modifier.fillMaxSize()) {
                    listPane(Modifier.width(paneWidth).fillMaxHeight())
                    AutomodPaneDivider(
                        onDelta = { deltaPx ->
                            leftWidth = (paneWidth + with(density) { deltaPx.toDp() }).coerceIn(LEFT_PANE_MIN_WIDTH, maxLeft)
                        }
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(end = 12.dp, bottom = 12.dp)
                            .clip(RoundedCornerShape(DETAIL_CORNER))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        AutomodDetailPane(
                            key = DetailKey(activeTab, if (activeTab == AutomodTab.WORDS) wordSelectedId else chatSelectedId),
                            wordRules = wordRules,
                            chatRules = chatRules,
                            currentChannelLogin = currentChannelLogin,
                            repository = repository,
                            onWordDeleted = { wordSelectedId = null },
                            onChatDeleted = { chatSelectedId = null }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutomodDetailPane(
    key: DetailKey,
    wordRules: List<AutomodRule>,
    chatRules: List<ChatRule>,
    currentChannelLogin: String?,
    repository: AutomodRepository,
    onWordDeleted: () -> Unit,
    onChatDeleted: () -> Unit
) {
    AnimatedContent(
        targetState = key,
        transitionSpec = {
            (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 28 }) togetherWith fadeOut(tween(140))
        },
        label = "automodDetail"
    ) { target ->
        when (target.tab) {
            AutomodTab.WORDS -> WordDetailContent(
                rule = wordRules.firstOrNull { it.id == target.id },
                currentChannelLogin = currentChannelLogin,
                onBack = null,
                onChange = { repository.upsert(it) },
                onDelete = { repository.delete(it.id); onWordDeleted() }
            )
            AutomodTab.CHAT_RULES -> ChatRuleDetailContent(
                rule = chatRules.firstOrNull { it.id == target.id },
                currentChannelLogin = currentChannelLogin,
                onBack = null,
                onChange = { repository.upsertChatRule(it) },
                onDelete = { repository.deleteChatRule(it.id); onChatDeleted() }
            )
        }
    }
}

@Composable
private fun AutomodMenu(onImport: () -> Unit, onExport: (ExportFormat) -> Unit, onInstallDefaults: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ChatoneIconButton(onClick = { open = true }, modifier = Modifier.size(32.dp)) {
            Icon(Lucide.Download, stringResource(Res.string.ui_options), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ChatoneDropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text(stringResource(Res.string.automod_import)) }, { open = false; onImport() })
            DropdownMenuItem({ Text(stringResource(Res.string.automod_export_json)) }, { open = false; onExport(ExportFormat.JSON) })
            DropdownMenuItem({ Text(stringResource(Res.string.automod_export_xlsx)) }, { open = false; onExport(ExportFormat.XLSX) })
            DropdownMenuItem({ Text(stringResource(Res.string.automod_export_csv)) }, { open = false; onExport(ExportFormat.CSV) })
            HorizontalDivider()
            DropdownMenuItem({ Text(stringResource(Res.string.automod_install_starter)) }, { open = false; onInstallDefaults() })
        }
    }
}
