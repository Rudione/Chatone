package io.rudione.chatone.domain.broadcast

import androidx.compose.runtime.Immutable
import io.rudione.chatone.domain.profile.StreamCategory

enum class ContentLabel(val twitchId: String) {
    POLITICS("DebatedSocialIssuesAndPolitics"),
    DRUGS("DrugsIntoxication"),
    SEXUAL_THEMES("SexualThemes"),
    VIOLENCE("ViolentGraphic"),
    GAMBLING("Gambling"),
    PROFANITY("ProfanityVulgarity");

    companion object {
        fun fromTwitchId(id: String): ContentLabel? = entries.firstOrNull { it.twitchId.equals(id, ignoreCase = true) }
    }
}

@Immutable
data class BroadcastSettings(
    val title: String,
    val category: StreamCategory?,
    val tags: List<String>,
    val language: String,
    val labels: Set<ContentLabel>,
    val brandedContent: Boolean
) {
    fun toReading(): BroadcastReading = BroadcastReading(
        title = title,
        category = category?.let { BroadcastCategoryRef.of(it.id, it.name) } ?: BroadcastCategoryRef.None,
        tags = tags,
        language = language
    )
}

@Immutable
data class BroadcastPatch(
    val title: String? = null,
    val category: StreamCategory? = null,
    val tags: List<String>? = null,
    val language: String? = null,
    val labels: Map<ContentLabel, Boolean>? = null,
    val brandedContent: Boolean? = null
) {
    val size: Int
        get() = listOfNotNull(title, category, tags, language, labels, brandedContent).size

    val isEmpty: Boolean get() = size == 0
}

fun BroadcastSettings.patchTo(draft: BroadcastSettings): BroadcastPatch {
    val labelChanges = ContentLabel.entries
        .filter { (it in labels) != (it in draft.labels) }
        .associateWith { it in draft.labels }
    return BroadcastPatch(
        title = draft.title.trim().takeIf { it != title.trim() },
        category = draft.category?.takeIf { it.id != category?.id },
        tags = draft.tags.takeIf { it != tags },
        language = draft.language.takeIf { !it.equals(language, ignoreCase = true) && it.isNotBlank() },
        labels = labelChanges.takeIf { it.isNotEmpty() },
        brandedContent = draft.brandedContent.takeIf { it != brandedContent }
    )
}

fun BroadcastSettings.apply(patch: BroadcastPatch): BroadcastSettings = copy(
    title = patch.title ?: title,
    category = patch.category ?: category,
    tags = patch.tags ?: tags,
    language = patch.language ?: language,
    labels = patch.labels?.let { changes ->
        (labels - changes.filterValues { !it }.keys) + changes.filterValues { it }.keys
    } ?: labels,
    brandedContent = patch.brandedContent ?: brandedContent
)

fun BroadcastSettings.rebase(oldBase: BroadcastSettings, newBase: BroadcastSettings): BroadcastSettings = BroadcastSettings(
    title = if (title == oldBase.title) newBase.title else title,
    category = if (category?.id == oldBase.category?.id) newBase.category else category,
    tags = if (tags == oldBase.tags) newBase.tags else tags,
    language = if (language == oldBase.language) newBase.language else language,
    labels = if (labels == oldBase.labels) newBase.labels else labels,
    brandedContent = if (brandedContent == oldBase.brandedContent) newBase.brandedContent else brandedContent
)

fun BroadcastSettings.applyChanges(changes: List<BroadcastChange>, artUrl: (String) -> String): BroadcastSettings =
    changes.fold(this) { settings, change ->
        when (change) {
            is BroadcastChange.Title -> settings.copy(title = change.after)
            is BroadcastChange.Category ->
                if (change.after.id.isNotBlank() && settings.category?.id == change.after.id) settings
                else settings.copy(
                    category = change.after.takeUnless { it.isEmpty }?.let { StreamCategory(it.id, it.name, artUrl(it.id)) }
                )
            is BroadcastChange.Tags -> {
                val removed = change.removed.mapTo(HashSet()) { it.lowercase() }
                val kept = settings.tags.filter { it.lowercase() !in removed }
                val known = kept.mapTo(HashSet()) { it.lowercase() }
                settings.copy(tags = kept + change.added.filter { it.lowercase() !in known })
            }
            is BroadcastChange.Language -> settings.copy(language = change.after)
        }
    }
