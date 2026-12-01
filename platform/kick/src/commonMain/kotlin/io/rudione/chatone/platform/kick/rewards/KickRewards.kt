package io.rudione.chatone.platform.kick.rewards

import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.auth.AccessTokens
import io.rudione.chatone.domain.platform.chat.ChatUser
import io.rudione.chatone.domain.platform.rewards.ChannelReward
import io.rudione.chatone.domain.platform.rewards.ChannelRewards
import io.rudione.chatone.domain.platform.rewards.RedemptionPage
import io.rudione.chatone.domain.platform.rewards.RewardDraft
import io.rudione.chatone.domain.platform.rewards.RewardRedemption
import io.rudione.chatone.platform.kick.KickIds
import io.rudione.chatone.platform.kick.api.KickRewardsApi
import io.rudione.chatone.platform.kick.api.dto.KickRedemptionPageDto
import io.rudione.chatone.platform.kick.api.dto.KickRewardItemDto
import io.rudione.chatone.platform.kick.api.dto.KickRewardDto
import io.rudione.chatone.platform.kick.chat.KickText
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Instant

internal class KickRewards(
    private val api: KickRewardsApi,
    private val tokens: AccessTokens
) : ChannelRewards {

    private val lock = SynchronizedObject()
    private val names = LinkedHashMap<Long, String>()

    override val maxResolveBatch: Int = MAX_BATCH

    override suspend fun rewards(owner: AccountRef): PlatformOutcome<List<ChannelReward>> =
        withToken(owner) { token ->
            when (val result = api.rewards(token)) {
                is PlatformOutcome.Failure -> result
                is PlatformOutcome.Success -> PlatformOutcome.Success(result.value.data.take(MAX_REWARDS).mapNotNull { it.toReward() })
            }
        }

    override suspend fun pending(owner: AccountRef, rewardId: String?, cursor: String?): PlatformOutcome<RedemptionPage> {
        if (rewardId != null && !ID.matches(rewardId)) return invalid()
        if (cursor != null && !CURSOR.matches(cursor)) return invalid()
        return withToken(owner) { token ->
            when (val result = api.pending(token, rewardId, cursor)) {
                is PlatformOutcome.Failure -> result
                is PlatformOutcome.Success -> PlatformOutcome.Success(result.value.toPage(token))
            }
        }
    }

    override suspend fun resolve(owner: AccountRef, redemptionIds: List<String>, accept: Boolean): PlatformOutcome<Set<String>> {
        val ids = redemptionIds.distinct()
        if (ids.isEmpty() || ids.size > MAX_BATCH || !ids.all(ID::matches)) return invalid()
        return withToken(owner) { token ->
            when (val result = api.resolve(token, ids, accept)) {
                is PlatformOutcome.Failure -> result
                is PlatformOutcome.Success -> PlatformOutcome.Success(result.value.data.map { it.id }.filter { it in ids }.toSet())
            }
        }
    }

    override suspend fun create(owner: AccountRef, draft: RewardDraft): PlatformOutcome<ChannelReward> {
        val body = draft.toBody(includePaused = false) ?: return invalid()
        return withToken(owner) { token -> api.create(token, body).toReward() }
    }

    override suspend fun update(owner: AccountRef, rewardId: String, draft: RewardDraft): PlatformOutcome<ChannelReward> {
        if (!ID.matches(rewardId)) return invalid()
        val body = draft.toBody(includePaused = true) ?: return invalid()
        return withToken(owner) { token -> api.update(token, rewardId, body).toReward() }
    }

    override suspend fun delete(owner: AccountRef, rewardId: String): PlatformOutcome<Unit> {
        if (!ID.matches(rewardId)) return invalid()
        return withToken(owner) { token -> api.delete(token, rewardId) }
    }

    private suspend fun KickRedemptionPageDto.toPage(token: String): RedemptionPage {
        val groups = data.take(MAX_REWARDS)
        val userIds = groups.filter { it.reward?.canManage != false }
            .flatMap { group -> group.redemptions.mapNotNull { it.redeemer?.userId?.takeIf { id -> id > 0 } } }
            .distinct()
        resolveNames(token, userIds)
        val items = groups.flatMap { group ->
            val reward = group.reward?.takeIf { ID.matches(it.id) } ?: return@flatMap emptyList()
            val title = KickText.clean(reward.title, MAX_TITLE)
            group.redemptions.take(MAX_PER_GROUP).mapNotNull { redemption ->
                val userId = redemption.redeemer?.userId?.takeIf { it > 0 } ?: return@mapNotNull null
                if (!ID.matches(redemption.id)) return@mapNotNull null
                val name = synchronized(lock) { names[userId] }?.takeIf { it.isNotEmpty() }
                RewardRedemption(
                    id = redemption.id,
                    rewardId = reward.id,
                    rewardTitle = title,
                    user = ChatUser(
                        userId = KickIds.user(userId),
                        login = name?.lowercase().orEmpty(),
                        displayName = name ?: userId.toString()
                    ),
                    input = redemption.userInput?.let { KickText.clean(it, MAX_INPUT) }?.takeIf { it.isNotBlank() },
                    redeemedAtMs = redemption.redeemedAt?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() } ?: 0
                )
            }
        }
        val next = pagination?.nextCursor?.takeIf { it.isNotBlank() && CURSOR.matches(it) }
        return RedemptionPage(items, next)
    }

    private suspend fun resolveNames(token: String, userIds: List<Long>) {
        val missing = synchronized(lock) { userIds.filter { it !in names } }
        missing.chunked(USERS_PER_CALL).forEach { chunk ->
            val result = api.users(token, chunk) as? PlatformOutcome.Success ?: return
            synchronized(lock) {
                chunk.forEach { names[it] = "" }
                result.value.data.forEach { user ->
                    val name = KickText.clean(user.name, MAX_NAME)
                    if (user.userId in chunk && name.isNotEmpty()) names[user.userId] = name
                }
                while (names.size > MAX_NAMES) names.remove(names.keys.first())
            }
        }
    }

    private fun RewardDraft.toBody(includePaused: Boolean): JsonObject? {
        val cleanTitle = KickText.clean(title, MAX_TITLE)
        val cleanDescription = KickText.clean(description, MAX_DESCRIPTION)
        if (cleanTitle.isEmpty() || cost !in 1..MAX_COST) return null
        return buildJsonObject {
            put("title", cleanTitle)
            put("cost", cost)
            put("description", cleanDescription)
            backgroundColor?.let { put("background_color", hexOf(it)) }
            put("is_enabled", enabled)
            put("is_user_input_required", inputRequired)
            put("should_redemptions_skip_request_queue", skipQueue)
            if (includePaused) put("is_paused", paused)
        }
    }

    private fun PlatformOutcome<KickRewardItemDto>.toReward(): PlatformOutcome<ChannelReward> =
        when (this) {
            is PlatformOutcome.Failure -> this
            is PlatformOutcome.Success -> value.data?.toReward()?.let { PlatformOutcome.Success(it) }
                ?: PlatformOutcome.Failure(PlatformFailure.Unexpected(BAD_REWARD))
        }

    private fun KickRewardDto.toReward(): ChannelReward? {
        if (!ID.matches(id)) return null
        return ChannelReward(
            id = id,
            title = KickText.clean(title, MAX_TITLE),
            description = KickText.clean(description, MAX_DESCRIPTION),
            cost = cost.coerceAtLeast(0),
            backgroundColor = backgroundColor?.let(::colorOf),
            enabled = isEnabled,
            paused = isPaused,
            inputRequired = isUserInputRequired,
            skipQueue = skipQueue,
            manageable = canManage != false
        )
    }

    private suspend fun <T> withToken(owner: AccountRef, block: suspend (String) -> PlatformOutcome<T>): PlatformOutcome<T> {
        if (owner.platform != PlatformId.Kick) return invalid()
        val token = tokens.forAccount(owner) ?: return PlatformOutcome.Failure(PlatformFailure.Unauthorized)
        return block(token)
    }

    private fun <T> invalid(): PlatformOutcome<T> = PlatformOutcome.Failure(PlatformFailure.InvalidInput)

    private fun colorOf(hex: String): Long? =
        hex.takeIf(COLOR::matches)?.removePrefix("#")?.toLongOrNull(16)?.let { 0xFF000000L or it }

    private fun hexOf(color: Long): String = "#" + (color and 0xFFFFFF).toString(16).padStart(6, '0')

    private companion object {
        const val MAX_BATCH = 25
        const val MAX_REWARDS = 64
        const val MAX_PER_GROUP = 500
        const val MAX_TITLE = 50
        const val MAX_DESCRIPTION = 200
        const val MAX_INPUT = 500
        const val MAX_NAME = 40
        const val MAX_NAMES = 2_048
        const val USERS_PER_CALL = 50
        const val MAX_COST = 1_000_000_000L
        const val BAD_REWARD = "bad_reward"
        val ID = Regex("[A-Za-z0-9]{1,64}")
        val CURSOR = Regex("[A-Za-z0-9+/=_-]{1,1024}")
        val COLOR = Regex("#[0-9a-fA-F]{6}")
    }
}
