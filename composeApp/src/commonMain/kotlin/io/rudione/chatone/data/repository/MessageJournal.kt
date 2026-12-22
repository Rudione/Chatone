package io.rudione.chatone.data.repository

import io.rudione.chatone.domain.model.ChatMessage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.time.Clock

internal expect fun pendingMessageDirectory(): String

internal class MessageJournal(
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val directory: () -> String
) {
    private val lock = Mutex()
    private val root by lazy { Path(directory()) }
    private val fs = SystemFileSystem
    private val session = now().toString().padStart(16, '0') +
        "-" + Random.nextLong().toULong().toString(16).padStart(16, '0')
    private val sizes = mutableMapOf<String, Long>()
    private var bytes = 0L
    private var loaded = false
    internal val reservedBytes: Long get() = bytes
    private var interruptedFiles = 0

    fun key(sequence: Long) = "$session-${sequence.toString().padStart(16, '0')}.batch"

    private fun load() {
        if (loaded) return
        val entries = if (fs.exists(root)) fs.list(root) else emptyList()
        val known = entries.filter { NAME.matches(it.name) }.associate {
            it.name to checkNotNull(fs.metadataOrNull(it)?.size)
        }
        val temporary = entries.filter { it.name.endsWith(".tmp") && NAME.matches(it.name.removeSuffix(".tmp")) }
            .filterNot { expired(it.name) && runCatching { fs.delete(it, mustExist = false) }.isSuccess }
        val remaining = temporary.sumOf { checkNotNull(fs.metadataOrNull(it)?.size) }
        interruptedFiles = temporary.size
        sizes.putAll(known)
        bytes = known.values.sum() + remaining
        loaded = true
    }

    suspend fun existing(excludeActiveSession: Boolean = false): List<String> = lock.withLock {
        load()
        sizes.keys.filterNot { excludeActiveSession && it.startsWith(session) }.sorted()
    }

    suspend fun save(key: String, messages: List<ChatMessage>) = lock.withLock {
        load()
        check(NAME.matches(key) && messages.size in 1..64)
        val data = Json.encodeToString(messages.map { message ->
            message.copy(
                isGrandMod = false, isFirstMessage = false, isHighlighted = false,
                customRewardId = null, rewardName = null, replyParentMsgId = null,
                replyParentUserLogin = null, replyParentDisplayName = null,
                replyParentMsgBody = null, replyThreadParentMsgId = null,
                bits = 0, sourceRoomId = null
            )
        })
        val size = data.encodeToByteArray().size.toLong()
        val old = sizes[key] ?: 0L
        check(size <= SEGMENT_LIMIT && size - old <= TOTAL_LIMIT - bytes)
        check(key in sizes || sizes.size + interruptedFiles < MAX_SEGMENTS)
        if (!fs.exists(root)) fs.createDirectories(root)
        val temp = Path(root, "$key.tmp")
        try {
            fs.sink(temp).buffered().use { it.writeString(data) }
            fs.atomicMove(temp, Path(root, key))
            bytes += size - old
            sizes[key] = size
        } catch (e: Exception) {
            runCatching { fs.delete(temp, mustExist = false) }
            throw e
        }
    }

    suspend fun read(key: String): List<ChatMessage>? = lock.withLock {
        check(key in sizes)
        val path = Path(root, key)
        val length = checkNotNull(fs.metadataOrNull(path)?.size)
        val messages = if (length in 1L..SEGMENT_LIMIT) decode(fs.source(path).buffered().use { it.readString() }) else null
        if (messages == null && expired(key)) forget(key)
        messages
    }

    private fun decode(text: String): List<ChatMessage>? = try {
        Json.decodeFromString<List<ChatMessage>>(text).takeIf {
            it.size in 1..64 && it.all(ChatMessage::hasStorageKey)
        }
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun expired(name: String): Boolean =
        now() - name.substringBefore('-').toLong() > KEEP_DAMAGED_MS

    suspend fun acknowledge(key: String) = lock.withLock { forget(key) }

    private fun forget(key: String) {
        val size = checkNotNull(sizes[key])
        fs.delete(Path(root, key), mustExist = false)
        sizes.remove(key)
        bytes -= size
    }

    private companion object {
        val NAME = Regex("[0-9]{16}-[0-9a-f]{16}-[0-9]{16}[.]batch")
        const val SEGMENT_LIMIT = 32L * 1024 * 1024
        const val TOTAL_LIMIT = 128L * 1024 * 1024
        const val MAX_SEGMENTS = 4096
        const val KEEP_DAMAGED_MS = 7L * 24 * 60 * 60 * 1000
    }
}
