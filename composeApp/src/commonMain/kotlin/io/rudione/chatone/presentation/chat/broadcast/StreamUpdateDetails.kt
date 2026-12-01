package io.rudione.chatone.presentation.chat.broadcast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_dashboard_category_none
import chatone.composeapp.generated.resources.stream_dashboard_language_other
import chatone.composeapp.generated.resources.stream_update_category
import chatone.composeapp.generated.resources.stream_update_header
import chatone.composeapp.generated.resources.stream_update_language
import chatone.composeapp.generated.resources.stream_update_tags
import chatone.composeapp.generated.resources.stream_update_title
import chatone.composeapp.generated.resources.stream_update_was
import io.rudione.chatone.domain.broadcast.BroadcastCategoryRef
import io.rudione.chatone.domain.broadcast.BroadcastChange
import io.rudione.chatone.domain.broadcast.BroadcastLanguages
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val StreamUpdateAccent = Color(0xFF4CC2E8)
internal val TagAddedTint = Color(0xFF5BD38A)

internal fun BroadcastChange.labelRes(): StringResource = when (this) {
    is BroadcastChange.Title -> Res.string.stream_update_title
    is BroadcastChange.Category -> Res.string.stream_update_category
    is BroadcastChange.Tags -> Res.string.stream_update_tags
    is BroadcastChange.Language -> Res.string.stream_update_language
}

@Composable
internal fun categoryName(category: BroadcastCategoryRef): String =
    category.name.takeIf { it.isNotBlank() } ?: stringResource(Res.string.stream_dashboard_category_none)

@Composable
internal fun languageName(code: String): String {
    if (code.equals(BroadcastLanguages.OTHER, ignoreCase = true)) return stringResource(Res.string.stream_dashboard_language_other)
    return BroadcastLanguages.find(code)?.endonym ?: code.uppercase()
}

@Composable
internal fun tagsLine(change: BroadcastChange.Tags, removedTint: Color) = buildAnnotatedString {
    change.added.forEachIndexed { index, tag ->
        if (index > 0) append("  ")
        withStyle(SpanStyle(color = TagAddedTint, fontWeight = FontWeight.SemiBold)) { append("+$tag") }
    }
    change.removed.forEachIndexed { index, tag ->
        if (index > 0 || change.added.isNotEmpty()) append("  ")
        withStyle(SpanStyle(color = removedTint, textDecoration = TextDecoration.LineThrough)) { append("−$tag") }
    }
}

@Composable
internal fun StreamUpdateDetails(changes: List<BroadcastChange>, fontSize: Float) {
    val scheme = MaterialTheme.colorScheme
    val dim = scheme.onSurfaceVariant.copy(alpha = 0.75f)
    Column(Modifier.widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(Res.string.stream_update_header),
            fontSize = (fontSize * 0.8f).sp,
            fontWeight = FontWeight.Bold,
            color = StreamUpdateAccent
        )
        changes.forEach { change ->
            Column {
                Text(stringResource(change.labelRes()), fontSize = (fontSize * 0.78f).sp, color = dim, fontWeight = FontWeight.SemiBold)
                when (change) {
                    is BroadcastChange.Title -> ValueWithPrevious(change.after, change.before, fontSize)
                    is BroadcastChange.Category -> ValueWithPrevious(categoryName(change.after), categoryName(change.before), fontSize)
                    is BroadcastChange.Language -> ValueWithPrevious(languageName(change.after), languageName(change.before), fontSize)
                    is BroadcastChange.Tags -> Text(tagsLine(change, dim), fontSize = fontSize.sp, color = scheme.onSurface)
                }
            }
        }
    }
}

@Composable
internal fun ValueWithPrevious(value: String, previous: String, fontSize: Float) {
    Column {
        Text(value, fontSize = fontSize.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
        WasLine(previous, fontSize)
    }
}

@Composable
internal fun WasLine(previous: String, fontSize: Float, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.stream_update_was)
    Text(
        buildAnnotatedString {
            append(label)
            append(' ')
            withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(previous) }
        },
        fontSize = (fontSize * 0.84f).sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = modifier
    )
}
