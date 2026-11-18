package io.rudione.chatone.presentation.unban

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.unban_comment_placeholder
import chatone.composeapp.generated.resources.unban_comments_empty
import chatone.composeapp.generated.resources.unban_comments_failed
import chatone.composeapp.generated.resources.unban_messages_empty
import chatone.composeapp.generated.resources.unban_messages_failed
import io.rudione.chatone.domain.unban.ChatHistoryLine
import io.rudione.chatone.domain.unban.UnbanRequest
import io.rudione.chatone.domain.unban.UnbanRequestContext
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.SendHorizontal
import io.rudione.chatone.presentation.chat.parseHexColor
import io.rudione.chatone.presentation.chat.rememberNickColors
import io.rudione.chatone.presentation.chat.timeline.ProfileTimelineFeed
import io.rudione.chatone.presentation.chat.timeline.TimelineEntry
import io.rudione.chatone.presentation.chat.timeline.TimelineSource
import io.rudione.chatone.presentation.chat.timeline.profileAuthor
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.ChatoneTextField
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun UnbanMessageFeed(
    request: UnbanRequest,
    context: UnbanRequestContext?,
    history: UnbanHistory<ChatHistoryLine>,
    channelLogin: String,
    onEvent: (UnbanRequestsEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val color = context?.chatColor
    val badges = context?.badges.orEmpty()
    val author = remember(request.userId, request.userLogin, request.label, color, badges, channelLogin) {
        profileAuthor(emptyList(), request.userId, request.userLogin, request.label, color, channelLogin).copy(badges = badges)
    }
    val entries = remember(history.items) {
        history.items
            .map { TimelineEntry.Past(it.id, it.text, it.sentAtMs ?: 0L, it.deleted) }
            .sortedBy { it.timestamp }
    }
    when {
        entries.isEmpty() && history.loading -> CenterSpinner(modifier)
        entries.isEmpty() && history.failed -> CenterNote(Res.string.unban_messages_failed, modifier)
        entries.isEmpty() && !history.hasMore -> CenterNote(Res.string.unban_messages_empty, modifier)
        else -> ProfileTimelineFeed(
            source = TimelineSource(
                entries = entries,
                isLoadingOlder = history.loading,
                canLoadOlder = history.hasMore,
                onLoadOlder = { onEvent(UnbanRequestsEvent.LoadMoreHistory) }
            ),
            author = author,
            nameColor = rememberNickColors().of(color, request.userLogin),
            modifier = modifier
        )
    }
}

@Composable
internal fun UnbanComments(detail: UnbanDetail, onEvent: (UnbanRequestsEvent) -> Unit, modifier: Modifier = Modifier) {
    val comments = detail.comments
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "composer", contentType = "composer") {
            CommentComposer(detail.commentDraft, detail.sendingComment, onEvent)
        }
        items(comments.items, key = { "c:${it.id}" }, contentType = { "comment" }) { comment ->
            val author = parseHexColor(comment.authorColor) ?: MaterialTheme.colorScheme.primary
            Column(
                Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(comment.authorName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = author)
                    comment.createdAtMs?.let {
                        Text(stamp(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(comment.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        item(key = "comments-footer", contentType = "footer") {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                when {
                    comments.loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    comments.failed && comments.items.isEmpty() -> NoteText(Res.string.unban_comments_failed)
                    comments.items.isEmpty() -> NoteText(Res.string.unban_comments_empty)
                    comments.hasMore -> {
                        LaunchedEffect(comments.items.size) { onEvent(UnbanRequestsEvent.LoadMoreHistory) }
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentComposer(draft: String, sending: Boolean, onEvent: (UnbanRequestsEvent) -> Unit) {
    ChatoneTextField(
        value = draft,
        onValueChange = { onEvent(UnbanRequestsEvent.EditComment(it)) },
        placeholder = stringResource(Res.string.unban_comment_placeholder),
        singleLine = false,
        maxLines = 4,
        enabled = !sending,
        modifier = Modifier.fillMaxWidth(),
        trailing = {
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                if (sending) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    ChatoneIconButton(onClick = { onEvent(UnbanRequestsEvent.SendComment) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Lucide.SendHorizontal,
                            null,
                            Modifier.size(16.dp),
                            tint = if (draft.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun CenterSpinner(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun CenterNote(text: StringResource, modifier: Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { NoteText(text) }
}

@Composable
private fun NoteText(text: StringResource) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}
