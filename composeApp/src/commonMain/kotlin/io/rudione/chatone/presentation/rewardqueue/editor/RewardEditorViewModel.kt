package io.rudione.chatone.presentation.rewardqueue.editor

import androidx.lifecycle.viewModelScope
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.reward_editor_deleted
import chatone.composeapp.generated.resources.reward_editor_failed
import chatone.composeapp.generated.resources.reward_editor_saved
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.data.platform.rewards.PlatformRewardManager
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.rewards.ChannelReward
import io.rudione.chatone.domain.platform.rewards.RewardDraft
import io.rudione.chatone.presentation.components.workspace.ToastTone
import io.rudione.chatone.presentation.text.uiText
import kotlinx.coroutines.launch

class RewardEditorViewModel(
    channelId: String,
    private val manager: PlatformRewardManager
) : BaseViewModel<RewardEditorState, RewardEditorEvent, RewardEditorEffect>(RewardEditorState(channelId = channelId)) {

    private val channel = channelId

    init {
        subscribeToEvents()
        load()
    }

    override suspend fun onEvent(event: RewardEditorEvent) {
        when (event) {
            RewardEditorEvent.Reload -> load()
            RewardEditorEvent.New -> update { it.copy(form = RewardForm(), showErrors = false) }
            is RewardEditorEvent.Edit -> state.value.rewards.firstOrNull { it.id == event.rewardId && it.manageable }?.let { reward ->
                update { it.copy(form = RewardForm.of(reward), showErrors = false) }
            }
            is RewardEditorEvent.ChangeForm -> update { it.copy(form = event.form.clamped()) }
            RewardEditorEvent.CancelForm -> update { it.copy(form = null, showErrors = false) }
            RewardEditorEvent.Save -> save()
            is RewardEditorEvent.SetEnabled -> patch(event.rewardId) { it.copy(enabled = event.enabled) }
            is RewardEditorEvent.SetPaused -> patch(event.rewardId) { it.copy(paused = event.paused) }
            is RewardEditorEvent.AskDelete -> update { st -> st.copy(confirmDelete = st.rewards.firstOrNull { it.id == event.rewardId && it.manageable }) }
            RewardEditorEvent.DismissDelete -> update { it.copy(confirmDelete = null) }
            RewardEditorEvent.ConfirmDelete -> delete()
        }
    }

    private fun load() {
        update { it.copy(loading = true, failed = false) }
        viewModelScope.launch {
            when (val result = manager.list(channel)) {
                is PlatformOutcome.Success -> update { it.copy(rewards = result.value.sortedFor(), loading = false) }
                is PlatformOutcome.Failure -> update { it.copy(loading = false, failed = true) }
            }
        }
    }

    private fun save() {
        val form = state.value.form ?: return
        val draft = form.toDraft()
        if (draft == null) {
            update { it.copy(showErrors = true) }
            return
        }
        if (state.value.saving) return
        update { it.copy(saving = true) }
        viewModelScope.launch {
            val rewardId = form.rewardId
            val result = if (rewardId == null) manager.create(channel, draft) else manager.update(channel, rewardId, draft)
            when (result) {
                is PlatformOutcome.Success -> {
                    update { st -> st.copy(rewards = st.rewards.upsert(result.value), form = null, saving = false, showErrors = false) }
                    toast(true)
                }
                is PlatformOutcome.Failure -> {
                    update { it.copy(saving = false) }
                    toast(false)
                }
            }
        }
    }

    private fun patch(rewardId: String, change: (RewardDraft) -> RewardDraft) {
        val reward = state.value.rewards.firstOrNull { it.id == rewardId && it.manageable } ?: return
        if (rewardId in state.value.busy) return
        val draft = change(RewardForm.of(reward).toDraft() ?: return)
        update { st -> st.copy(busy = st.busy + rewardId, rewards = st.rewards.upsert(reward.copy(enabled = draft.enabled, paused = draft.paused))) }
        viewModelScope.launch {
            when (val result = manager.update(channel, rewardId, draft)) {
                is PlatformOutcome.Success -> {
                    update { st -> st.copy(busy = st.busy - rewardId, rewards = st.rewards.upsert(result.value)) }
                    sendEffect(RewardEditorEffect.Changed)
                }
                is PlatformOutcome.Failure -> {
                    update { st -> st.copy(busy = st.busy - rewardId, rewards = st.rewards.upsert(reward)) }
                    toast(false)
                }
            }
        }
    }

    private fun delete() {
        val target = state.value.confirmDelete ?: return
        update { st -> st.copy(confirmDelete = null, busy = st.busy + target.id) }
        viewModelScope.launch {
            when (manager.delete(channel, target.id)) {
                is PlatformOutcome.Success -> {
                    update { st -> st.copy(busy = st.busy - target.id, rewards = st.rewards.filterNot { it.id == target.id }) }
                    sendEffect(RewardEditorEffect.Toast(uiText(Res.string.reward_editor_deleted), ToastTone.SUCCESS))
                    sendEffect(RewardEditorEffect.Changed)
                }
                is PlatformOutcome.Failure -> {
                    update { st -> st.copy(busy = st.busy - target.id) }
                    toast(false)
                }
            }
        }
    }

    private fun toast(success: Boolean) {
        if (success) {
            sendEffect(RewardEditorEffect.Toast(uiText(Res.string.reward_editor_saved), ToastTone.SUCCESS))
            sendEffect(RewardEditorEffect.Changed)
        } else {
            sendEffect(RewardEditorEffect.Toast(uiText(Res.string.reward_editor_failed), ToastTone.ERROR))
        }
    }

    private fun RewardForm.clamped(): RewardForm = copy(
        title = title.take(RewardForm.MAX_TITLE),
        cost = cost.filter(Char::isDigit).take(MAX_COST_DIGITS),
        description = description.take(RewardForm.MAX_DESCRIPTION)
    )

    private fun List<ChannelReward>.upsert(reward: ChannelReward): List<ChannelReward> =
        (filterNot { it.id == reward.id } + reward).sortedFor()

    private fun List<ChannelReward>.sortedFor(): List<ChannelReward> =
        sortedWith(compareByDescending<ChannelReward> { it.manageable }.thenBy { it.cost }.thenBy { it.title })

    private companion object {
        const val MAX_COST_DIGITS = 9
    }
}
