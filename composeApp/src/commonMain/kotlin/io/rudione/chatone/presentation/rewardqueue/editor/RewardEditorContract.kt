package io.rudione.chatone.presentation.rewardqueue.editor

import io.rudione.chatone.base.UIEffect
import io.rudione.chatone.base.UiEvent
import io.rudione.chatone.base.UiState
import io.rudione.chatone.domain.platform.rewards.ChannelReward
import io.rudione.chatone.domain.platform.rewards.RewardDraft
import io.rudione.chatone.presentation.components.workspace.ToastTone
import io.rudione.chatone.presentation.text.UiText

enum class RewardFormError { TITLE, COST }

data class RewardForm(
    val rewardId: String? = null,
    val title: String = "",
    val cost: String = "",
    val description: String = "",
    val inputRequired: Boolean = false,
    val skipQueue: Boolean = false,
    val enabled: Boolean = true,
    val paused: Boolean = false,
    val backgroundColor: Long? = null
) {
    val errors: Set<RewardFormError>
        get() = buildSet {
            if (title.isBlank() || title.trim().length > MAX_TITLE) add(RewardFormError.TITLE)
            if ((cost.trim().toLongOrNull() ?: 0) < 1) add(RewardFormError.COST)
        }

    fun toDraft(): RewardDraft? = if (errors.isNotEmpty()) null else RewardDraft(
        title = title.trim(),
        cost = cost.trim().toLong(),
        description = description.trim(),
        backgroundColor = backgroundColor,
        enabled = enabled,
        paused = paused,
        inputRequired = inputRequired,
        skipQueue = skipQueue
    )

    companion object {
        const val MAX_TITLE = 50
        const val MAX_DESCRIPTION = 200

        fun of(reward: ChannelReward) = RewardForm(
            rewardId = reward.id,
            title = reward.title,
            cost = reward.cost.toString(),
            description = reward.description,
            inputRequired = reward.inputRequired,
            skipQueue = reward.skipQueue,
            enabled = reward.enabled,
            paused = reward.paused,
            backgroundColor = reward.backgroundColor
        )
    }
}

data class RewardEditorState(
    val channelId: String,
    val rewards: List<ChannelReward> = emptyList(),
    val loading: Boolean = true,
    val failed: Boolean = false,
    val form: RewardForm? = null,
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val busy: Set<String> = emptySet(),
    val confirmDelete: ChannelReward? = null
) : UiState

sealed interface RewardEditorEvent : UiEvent {
    data object Reload : RewardEditorEvent
    data object New : RewardEditorEvent
    data class Edit(val rewardId: String) : RewardEditorEvent
    data class ChangeForm(val form: RewardForm) : RewardEditorEvent
    data object Save : RewardEditorEvent
    data object CancelForm : RewardEditorEvent
    data class SetEnabled(val rewardId: String, val enabled: Boolean) : RewardEditorEvent
    data class SetPaused(val rewardId: String, val paused: Boolean) : RewardEditorEvent
    data class AskDelete(val rewardId: String) : RewardEditorEvent
    data object ConfirmDelete : RewardEditorEvent
    data object DismissDelete : RewardEditorEvent
}

sealed interface RewardEditorEffect : UIEffect {
    data class Toast(val message: UiText, val tone: ToastTone) : RewardEditorEffect
    data object Changed : RewardEditorEffect
}
