package io.rudione.chatone.presentation.chat.events

import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.chat_vm_channel_not_found
import chatone.composeapp.generated.resources.chat_vm_failed_to_cancel_raid
import chatone.composeapp.generated.resources.chat_vm_failed_to_resolve_user_for_raid
import chatone.composeapp.generated.resources.chat_vm_failed_to_send_raid_now
import chatone.composeapp.generated.resources.chat_vm_failed_to_start_raid
import chatone.composeapp.generated.resources.chat_vm_failed_to_start_raid_alt
import chatone.composeapp.generated.resources.chat_vm_only_the_broadcaster_or_a_channel
import chatone.composeapp.generated.resources.chat_vm_only_the_broadcaster_or_a_channel_alt
import chatone.composeapp.generated.resources.chat_vm_raid_none_active
import chatone.composeapp.generated.resources.chat_vm_raid_self
import chatone.composeapp.generated.resources.chat_vm_raid_target_restricted
import chatone.composeapp.generated.resources.chat_vm_you_must_be_the_broadcaster_or_alt
import io.rudione.chatone.data.repository.RaidActor
import io.rudione.chatone.data.repository.RaidGateway
import io.rudione.chatone.domain.raid.ActiveRaid
import io.rudione.chatone.domain.raid.RaidAccess
import io.rudione.chatone.domain.raid.RaidAction
import io.rudione.chatone.domain.raid.RaidException
import io.rudione.chatone.domain.raid.RaidFailure
import io.rudione.chatone.domain.raid.RaidLifecycle
import io.rudione.chatone.domain.raid.RaidPhase
import io.rudione.chatone.domain.raid.RaidUpdate
import io.rudione.chatone.presentation.chat.ChatState
import io.rudione.chatone.presentation.text.UiText
import io.rudione.chatone.presentation.text.uiText
import io.rudione.chatone.util.Result
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Clock

internal class RaidController(
    private val scope: CoroutineScope,
    private val gateway: RaidGateway,
    private val getState: () -> ChatState,
    private val update: ((ChatState) -> ChatState) -> Unit,
    private val onError: (UiText) -> Unit,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    private enum class Command { START, CANCEL, LAUNCH }

    private var phaseJob: Job? = null
    private var accessJob: Job? = null
    private var avatarJob: Job? = null
    private val editorByChannel = mutableMapOf<String, Boolean>()
    private val finishedAt = mutableMapOf<String, Long>()

    fun reset() {
        phaseJob?.cancel()
        accessJob?.cancel()
        avatarJob?.cancel()
        phaseJob = null
        accessJob = null
        avatarJob = null
    }

    fun onRaidUpdate(channelId: String, signal: RaidUpdate) {
        if (signal.phase == RaidPhase.COUNTDOWN && isSuppressed(signal)) return
        accept(channelId, signal)
    }

    fun resolveAccess() {
        val s = getState()
        val channelId = s.channelId
        if (channelId.isEmpty()) return
        if (s.isBroadcaster) return grant(channelId, RaidAccess.BROADCASTER)
        editorByChannel[channelId]?.let { return grant(channelId, accessOf(it)) }
        if (s.currentAccessToken.isEmpty() || s.channelLogin.isEmpty() || accessJob?.isActive == true) return
        val actor = actorOf(s)
        accessJob = scope.launch {
            val result = gateway.isEditor(actor)
            if (result is Result.Success) {
                editorByChannel[channelId] = result.data
                grant(channelId, accessOf(result.data))
            }
        }
    }

    fun start(targetLogin: String) {
        val s = getState()
        val login = targetLogin.trim().removePrefix("@").lowercase()
        if (login.isEmpty() || s.channelId.isEmpty() || s.currentAccessToken.isEmpty()) return
        if (!mayControl(s)) return onError(noAccessText(Command.START))
        val actor = actorOf(s)
        scope.launch {
            val target = when (val found = gateway.findChannel(login, actor.accessToken)) {
                is Result.Success -> found.data
                else -> return@launch onError(uiText(Res.string.chat_vm_failed_to_resolve_user_for_raid))
            } ?: return@launch onError(uiText(Res.string.chat_vm_channel_not_found, login))
            if (target.id == actor.channelId) return@launch onError(uiText(Res.string.chat_vm_raid_self))
            when (val started = gateway.start(actor, target.id)) {
                is Result.Success -> accept(actor.channelId, RaidUpdate(RaidPhase.COUNTDOWN, started.data, target))
                is Result.Error -> report(Command.START, started.exception)
                Result.Loading -> Unit
            }
        }
    }

    fun cancel() = control(Command.CANCEL) { gateway.cancel(it) }

    fun launchNow() = control(Command.LAUNCH) { gateway.launchNow(it) }

    private fun control(command: Command, call: suspend (RaidActor) -> Result<Unit>) {
        val s = getState()
        val raid = s.raid
        if (s.channelId.isEmpty() || s.currentAccessToken.isEmpty()) return
        if (raid != null && (!raid.isCountingDown || raid.pendingAction != null)) return
        if (command == Command.LAUNCH && raid != null && now() < raid.launchUnlocksAtMs) return
        if (!mayControl(s)) return onError(noAccessText(command))
        val channelId = s.channelId
        val action = if (command == Command.LAUNCH) RaidAction.LAUNCH else RaidAction.CANCEL
        setPending(channelId, action)
        scope.launch {
            when (val result = call(actorOf(s))) {
                is Result.Success -> {
                    val phase = if (command == Command.LAUNCH) RaidPhase.LAUNCHED else RaidPhase.CANCELLED
                    accept(channelId, RaidUpdate(phase, raid?.id, raid?.target))
                }
                is Result.Error -> {
                    setPending(channelId, null)
                    if ((result.exception as? RaidException)?.failure == RaidFailure.NO_ACTIVE_RAID) dismiss(channelId)
                    report(command, result.exception)
                }
                Result.Loading -> setPending(channelId, null)
            }
        }
    }

    private fun accept(channelId: String, signal: RaidUpdate) {
        if (channelId.isEmpty() || channelId != getState().channelId) return
        var changed = false
        update { st ->
            val next = if (st.channelId == channelId) RaidLifecycle.reduce(st.raid, signal, now()) else st.raid
            changed = next != st.raid
            if (changed) st.copy(raid = next) else st
        }
        if (!changed) return
        val raid = getState().takeIf { it.channelId == channelId }?.raid
        if (raid != null && !raid.isCountingDown) rememberFinished(raid)
        schedule(channelId, raid)
        if (signal.phase == RaidPhase.COUNTDOWN && raid != null) {
            resolveAccess()
            loadAvatarIfMissing(channelId, raid)
        }
    }

    private fun schedule(channelId: String, raid: ActiveRaid?) {
        phaseJob?.cancel()
        phaseJob = raid?.let { current ->
            scope.launch {
                if (current.isCountingDown) {
                    delay((current.endsAtMs + RaidLifecycle.SEND_GRACE_MS - now()).coerceAtLeast(0L))
                    accept(channelId, RaidUpdate(RaidPhase.LAUNCHED, current.id, current.target))
                } else {
                    delay(current.lingerMs)
                    dismiss(channelId, current)
                }
            }
        }
    }

    private fun dismiss(channelId: String, expected: ActiveRaid? = null) {
        update { st ->
            val raid = st.raid
            when {
                st.channelId != channelId || raid == null -> st
                expected != null && (raid.phase != expected.phase || raid.startedAtMs != expected.startedAtMs) -> st
                else -> {
                    rememberFinished(raid)
                    st.copy(raid = null)
                }
            }
        }
    }

    private fun setPending(channelId: String, action: RaidAction?) {
        update { st ->
            val raid = st.raid
            if (st.channelId != channelId || raid == null || !raid.isCountingDown || raid.pendingAction == action) st
            else st.copy(raid = raid.copy(pendingAction = action))
        }
    }

    private fun loadAvatarIfMissing(channelId: String, raid: ActiveRaid) {
        val token = getState().currentAccessToken
        if (raid.target.avatarUrl != null || raid.target.login.isEmpty() || token.isEmpty()) return
        if (avatarJob?.isActive == true) return
        val target = raid.target
        avatarJob = scope.launch {
            val url = gateway.avatarOf(target.login, token) ?: return@launch
            update { st ->
                val current = st.raid
                if (st.channelId != channelId || current == null || !current.target.isSameChannel(target)) st
                else st.copy(raid = current.copy(target = current.target.copy(avatarUrl = url)))
            }
        }
    }

    private fun grant(channelId: String, access: RaidAccess) {
        update { st -> if (st.channelId != channelId || st.raidAccess == access) st else st.copy(raidAccess = access) }
    }

    private fun mayControl(s: ChatState): Boolean =
        s.isBroadcaster || s.raidAccess != RaidAccess.NONE || editorByChannel[s.channelId] == null

    private fun isSuppressed(signal: RaidUpdate): Boolean {
        val time = now()
        finishedAt.entries.removeAll { time - it.value > FINISHED_MEMORY_MS }
        signal.raidId?.let { return idKey(it) in finishedAt }
        val finished = signal.target?.let { finishedAt[targetKey(it.id)] } ?: return false
        return time - finished < ANONYMOUS_SUPPRESS_MS
    }

    private fun rememberFinished(raid: ActiveRaid) {
        val time = now()
        raid.id?.let { finishedAt.getOrPut(idKey(it)) { time } }
        finishedAt.getOrPut(targetKey(raid.target.id)) { time }
    }

    private fun report(command: Command, error: Throwable) {
        val failure = (error as? RaidException)?.failure ?: RaidFailure.UNKNOWN
        onError(
            when (failure) {
                RaidFailure.NO_ACCESS -> noAccessText(command)
                RaidFailure.SELF_RAID -> uiText(Res.string.chat_vm_raid_self)
                RaidFailure.NO_ACTIVE_RAID -> uiText(Res.string.chat_vm_raid_none_active)
                RaidFailure.TARGET_RESTRICTED -> uiText(Res.string.chat_vm_raid_target_restricted)
                RaidFailure.UNKNOWN -> failureText(command, error.message?.takeIf { it.isNotBlank() })
            }
        )
    }

    private fun noAccessText(command: Command): UiText = uiText(
        when (command) {
            Command.START -> Res.string.chat_vm_only_the_broadcaster_or_a_channel
            Command.CANCEL -> Res.string.chat_vm_only_the_broadcaster_or_a_channel_alt
            Command.LAUNCH -> Res.string.chat_vm_you_must_be_the_broadcaster_or_alt
        }
    )

    private fun failureText(command: Command, reason: String?): UiText = when (command) {
        Command.START -> reason?.let { uiText(Res.string.chat_vm_failed_to_start_raid_alt, it) }
            ?: uiText(Res.string.chat_vm_failed_to_start_raid)
        Command.CANCEL -> uiText(Res.string.chat_vm_failed_to_cancel_raid)
        Command.LAUNCH -> uiText(Res.string.chat_vm_failed_to_send_raid_now, reason.orEmpty())
    }

    private fun accessOf(isEditor: Boolean): RaidAccess = if (isEditor) RaidAccess.EDITOR else RaidAccess.NONE

    private fun actorOf(s: ChatState) = RaidActor(
        channelId = s.channelId,
        channelLogin = s.channelLogin,
        accessToken = s.currentAccessToken,
        isBroadcaster = s.isBroadcaster
    )

    private fun idKey(id: String) = "id:$id"

    private fun targetKey(id: String) = "target:$id"

    private companion object {
        const val FINISHED_MEMORY_MS = 120_000L
        const val ANONYMOUS_SUPPRESS_MS = 15_000L
    }
}
