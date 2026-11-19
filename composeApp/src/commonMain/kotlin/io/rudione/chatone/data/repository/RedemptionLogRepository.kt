package io.rudione.chatone.data.repository

import com.russhwolf.settings.Settings
import io.rudione.chatone.domain.points.RedemptionBackfill
import io.rudione.chatone.domain.points.RedemptionLog
import io.rudione.chatone.domain.points.RewardRedemption
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlin.time.Clock

@Serializable
internal data class StoredRedemption(
    val id: String,
    val rewardId: String,
    val rewardTitle: String,
    val cost: Long,
    val userId: String,
    val login: String,
    val displayName: String,
    val redeemedAtMs: Long,
    val imageUrl: String? = null,
    val backgroundColor: Long? = null
)

internal object RedemptionLogCodec {
    const val MAX_PER_CHANNEL = 80
    const val MAX_CHANNELS = 40
    private val CHANNEL_ID = Regex("^[0-9]{1,20}$")
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), ListSerializer(StoredRedemption.serializer()))

    fun decode(raw: String?): Map<String, List<StoredRedemption>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString(serializer, raw) }
            .getOrDefault(emptyMap())
            .filterKeys(CHANNEL_ID::matches)
    }

    fun encode(entries: Map<String, List<StoredRedemption>>, nowMs: Long): String {
        val cutoff = nowMs - RedemptionBackfill.WINDOW_MS
        val bounded = entries
            .mapValues { (_, items) -> items.filter { it.redeemedAtMs >= cutoff }.takeLast(MAX_PER_CHANNEL) }
            .filterValues { it.isNotEmpty() }
            .entries
            .sortedByDescending { (_, items) -> items.last().redeemedAtMs }
            .take(MAX_CHANNELS)
            .associate { it.key to it.value }
        return json.encodeToString(serializer, bounded)
    }

    fun isStorable(channelId: String): Boolean = CHANNEL_ID.matches(channelId)

    fun toStored(redemption: RewardRedemption): StoredRedemption = StoredRedemption(
        id = redemption.id.take(MAX_FIELD),
        rewardId = redemption.rewardId.take(MAX_FIELD),
        rewardTitle = redemption.rewardTitle.take(MAX_TITLE),
        cost = redemption.cost,
        userId = redemption.userId.take(MAX_FIELD),
        login = redemption.login.take(MAX_FIELD),
        displayName = redemption.displayName.take(MAX_FIELD),
        redeemedAtMs = redemption.redeemedAtMs,
        imageUrl = redemption.imageUrl?.takeIf { it.startsWith("https://") }?.take(MAX_URL),
        backgroundColor = redemption.backgroundColor
    )

    fun toDomain(channelId: String, stored: StoredRedemption): RewardRedemption = RewardRedemption(
        id = stored.id,
        channelId = channelId,
        rewardId = stored.rewardId,
        rewardTitle = stored.rewardTitle,
        cost = stored.cost,
        userId = stored.userId,
        login = stored.login,
        displayName = stored.displayName,
        userInput = null,
        redeemedAtMs = stored.redeemedAtMs,
        imageUrl = stored.imageUrl,
        backgroundColor = stored.backgroundColor,
        queued = false
    )

    private const val MAX_FIELD = 64
    private const val MAX_TITLE = 200
    private const val MAX_URL = 512
}

class RedemptionLogRepository(
    private val settings: Settings,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : RedemptionLog {

    private val lock = SynchronizedObject()
    private val entries: MutableMap<String, List<StoredRedemption>> by lazy {
        RedemptionLogCodec.decode(settings.getStringOrNull(KEY)).toMutableMap()
    }

    override fun record(redemption: RewardRedemption) {
        val channelId = redemption.channelId
        if (!RedemptionLogCodec.isStorable(channelId) || redemption.id.isBlank() || redemption.carriesChatMessage) return
        val encoded = synchronized(lock) {
            val current = entries[channelId].orEmpty()
            if (current.any { it.id == redemption.id }) return
            entries[channelId] = (current + RedemptionLogCodec.toStored(redemption)).sortedBy { it.redeemedAtMs }
            RedemptionLogCodec.encode(entries, now())
        }
        settings.putString(KEY, encoded)
    }

    override fun recent(channelId: String, sinceMs: Long): List<RewardRedemption> = synchronized(lock) {
        entries[channelId].orEmpty()
            .filter { it.redeemedAtMs >= sinceMs }
            .map { RedemptionLogCodec.toDomain(channelId, it) }
    }

    private companion object {
        const val KEY = "reward_redemption_log_v1"
    }
}
