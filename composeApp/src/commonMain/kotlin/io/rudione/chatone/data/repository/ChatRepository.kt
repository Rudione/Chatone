package io.rudione.chatone.data.repository

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.local.ChatoneDatabase
import io.rudione.chatone.data.local.MessageEntity
import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.remote.TwitchIrcClient
import io.rudione.chatone.domain.model.Channel
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent
import io.rudione.chatone.domain.model.TwitchAccount
import io.rudione.chatone.util.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal fun ChatoneDatabase.persistMessages(messages: List<ChatMessage>, onlyMissing: Boolean = false) {
    if (messages.isEmpty()) return
    messageQueries.transaction {
        // Walk recovered packets backwards so the last copy of a key wins just
        // as in normal INSERT OR REPLACE, without touching pre-existing rows.
        val toWrite = if (onlyMissing) messages.asReversed() else messages
        toWrite.forEach { persistMessage(it, onlyMissing) }
        // Most batches have only provider IDs. Probe the indexed prefix once
        // after writing, so both delivery orders see the same transaction.
        if (messageQueries.hasTemporaryRooms().executeAsOne()) {
            val unresolved = mutableListOf<String>()
            for (message in messages) {
                if (!message.hasStorageKey()) continue
                if (message.channelId.trim(' ').isEmpty()) {
                    unresolved.add(message.id)
                } else {
                    messageQueries.deleteTemporaryMessage(message.channelName, message.id)
                }
            }
            // Seek once per room, then use both columns of the existing primary key.
            // A lookup by id alone would scan the entire cache for every late batch.
            if (unresolved.isNotEmpty()) {
                val rooms = generateSequence("") { previous ->
                    messageQueries.nextStoredRoom(previous).executeAsOneOrNull()
                }.drop(1).filterNot { it.startsWith(TAB_PREFIX) }
                for (keys in rooms.chunked(400)) {
                    for (ids in unresolved.chunked(500)) {
                        for (row in messageQueries.resolvedMessages(keys, ids).executeAsList()) {
                            messageQueries.deleteTemporaryMessage(row.login, row.id)
                        }
                    }
                }
            }
        }
    }
}

// Tab keys are already namespaced by platform. Never treat them as provider room IDs.
private const val TAB_PREFIX = "tab:"

internal fun ChatMessage.hasStorageKey(): Boolean =
    id.isNotBlank() && (channelId.trim(' ').isNotEmpty() || channelName.trim(' ').isNotEmpty())

private fun ChatoneDatabase.persistMessage(message: ChatMessage, onlyMissing: Boolean) {
    // Match SQLite trim()/lower() in 1.sqm, including their space/ASCII semantics.
    // No suitable channel key means we cannot place this message in a local history.
    // Keep the live delivery independent of this cache write.
    if (!message.hasStorageKey()) return
    val room = if (message.channelId.trim(' ').isEmpty()) {
        TAB_PREFIX + message.channelName.map { if (it in 'A'..'Z') it.lowercaseChar() else it }.joinToString("")
    } else message.channelId
    if (onlyMissing && messageQueries.hasStoredMessage(room, message.id).executeAsOne()) return
    messageQueries.insertMessage(
        id = message.id,
        channelId = room,
        channelName = message.channelName,
        userId = message.userId,
        username = message.username,
        displayName = message.displayName,
        message = message.message,
        timestamp = message.timestamp,
        color = message.color,
        badges = if (message.badges.isEmpty()) "[]" else Json.encodeToString(message.badges),
        emotes = if (message.emotes.isEmpty()) "[]" else Json.encodeToString(message.emotes),
        isModerator = if (message.isModerator) 1 else 0,
        isSubscriber = if (message.isSubscriber) 1 else 0,
        isVip = if (message.isVip) 1 else 0,
        isBroadcaster = if (message.isBroadcaster) 1 else 0,
        isMention = if (message.isMention) 1 else 0,
        isAction = if (message.isAction) 1 else 0,
        gifs = if (message.gifs.isEmpty()) "[]" else Json.encodeToString(message.gifs)
    )
}

internal fun ChatoneDatabase.persistChannel(channel: Channel, joinedAt: Long) = transaction {
    val live = if (channel.isLive) 1L else 0L
    with(channelQueries) {
        if (getChannelById(channel.id).executeAsOneOrNull() == null) {
            insertOrUpdateChannel(
                channel.id, channel.login, channel.displayName, channel.profileImageUrl,
                channel.description, channel.viewerCount.toLong(), live, channel.gameName,
                channel.title, 0L, joinedAt
            )
        } else {
            updateChannelMetadata(
                channel.login, channel.displayName, channel.profileImageUrl, channel.description,
                channel.viewerCount.toLong(), live, channel.gameName, channel.title, joinedAt, channel.id
            )
        }
    }
}

interface ChatRepository {
    val messages: SharedFlow<ChatMessage>
    val events: SharedFlow<IrcEvent>
    val connectionState: StateFlow<TwitchIrcClient.ConnectionState>

    suspend fun connect(account: TwitchAccount)
    suspend fun connectAnonymous()
    suspend fun disconnect()
    fun reconnect()
    fun reconnectIfFailed()
    suspend fun joinChannel(channelName: String)
    suspend fun partChannel(channelName: String)
    suspend fun sendMessage(channelName: String, message: String)
    suspend fun searchChannels(query: String, accessToken: String): Result<List<Channel>>
    suspend fun getChannelInfo(channelLogin: String, accessToken: String): Result<Channel?>
    suspend fun saveChannel(channel: Channel)
    suspend fun getChannels(): Flow<List<Channel>>
    suspend fun getFavoriteChannels(): Flow<List<Channel>>
    suspend fun updateFavorite(channelId: String, isFavorite: Boolean)
    suspend fun saveMessage(message: ChatMessage)
    suspend fun saveMessages(messages: List<ChatMessage>)
    suspend fun getLocalHistoryForChannel(channelId: String, limit: Long = 200): List<ChatMessage>
    suspend fun getMessagesForChannel(channelId: String, limit: Long): Flow<List<ChatMessage>>
    suspend fun getLocalHistoryForUser(channelId: String, userId: String, limit: Long = 500): List<ChatMessage>
}

class ChatRepositoryImpl(
    private val ircClient: TwitchIrcClient,
    private val apiClient: TwitchApiClient,
    private val database: ChatoneDatabase
) : ChatRepository {

    companion object {
        private const val TAG = "ChatRepository"
    }

    override val messages: SharedFlow<ChatMessage> = ircClient.messages
    override val events: SharedFlow<IrcEvent> = ircClient.events
    override val connectionState: StateFlow<TwitchIrcClient.ConnectionState> = ircClient.connectionState

    override suspend fun connect(account: TwitchAccount) {
        Napier.d("Connecting authenticated IRC", tag = TAG)
        ircClient.connect(account.login, account.accessToken)
    }

    override suspend fun connectAnonymous() {
        Napier.d("Connecting IRC anonymously", tag = TAG)
        ircClient.connect("justinfan12345", "")
    }

    override suspend fun disconnect() {
        Napier.d("Disconnecting IRC", tag = TAG)
        ircClient.disconnect()
    }

    override fun reconnect() = ircClient.reconnect()

    override fun reconnectIfFailed() {
        ircClient.reconnectIfFailed()
    }

    override suspend fun joinChannel(channelName: String) {
        if (!ChannelRef.isTwitchKey(channelName)) return
        Napier.d("Joining channel", tag = TAG)
        ircClient.joinChannel(channelName)

        database.channelQueries.updateLastJoinedByLogin(Clock.System.now().toEpochMilliseconds(), channelName)
    }

    override suspend fun partChannel(channelName: String) {
        if (!ChannelRef.isTwitchKey(channelName)) return
        Napier.d("Leaving channel", tag = TAG)
        ircClient.partChannel(channelName)
    }

    override suspend fun sendMessage(channelName: String, message: String) {
        if (!ChannelRef.isTwitchKey(channelName)) return
        ircClient.sendMessage(channelName, message)
    }

    override suspend fun searchChannels(query: String, accessToken: String): Result<List<Channel>> {
        return try {
            val result = apiClient.searchChannels(accessToken, query)
            if (result is Result.Success) {
                val channels = result.data.data.map { channelData ->
                    Channel(
                        id = channelData.id,
                        login = channelData.broadcasterLogin,
                        displayName = channelData.displayName,
                        profileImageUrl = channelData.thumbnailUrl,
                        description = channelData.title,
                        viewerCount = 0,
                        isLive = channelData.isLive,
                        gameName = channelData.gameName,
                        title = channelData.title
                    )
                }
                Result.Success(channels)
            } else {
                Result.Error(Exception("Failed to search channels"))
            }
        } catch (e: Exception) {
            Napier.e("Failed to search channels (${e::class.simpleName})", tag = TAG)
            Result.Error(e)
        }
    }

    override suspend fun getChannelInfo(channelLogin: String, accessToken: String): Result<Channel?> {
        return try {
            val userResult = apiClient.getUsers(accessToken, logins = listOf(channelLogin))
            if (userResult !is Result.Success || userResult.data.data.isEmpty()) {
                return Result.Success(null)
            }

            val userData = userResult.data.data.first()

            val streamResult = apiClient.getStreams(accessToken, userLogins = listOf(channelLogin))
            val streamData = if (streamResult is Result.Success && streamResult.data.data.isNotEmpty()) {
                streamResult.data.data.first()
            } else null

            val channel = Channel(
                id = userData.id,
                login = userData.login,
                displayName = userData.displayName,
                profileImageUrl = userData.profileImageUrl,
                description = userData.description,
                viewerCount = streamData?.viewerCount ?: 0,
                isLive = streamData != null,
                gameName = streamData?.gameName ?: "",
                title = streamData?.title ?: ""
            )

            Result.Success(channel)
        } catch (e: Exception) {
            Napier.e("Failed to get channel info (${e::class.simpleName})", tag = TAG)
            Result.Error(e)
        }
    }

    override suspend fun saveChannel(channel: Channel) {
        database.persistChannel(channel, Clock.System.now().toEpochMilliseconds())
        Napier.d("Channel saved", tag = TAG)
    }

    override suspend fun getChannels(): Flow<List<Channel>> = flow {
        val channels = database.channelQueries.getAllChannels()
            .executeAsList()
            .map { entity ->
                Channel(
                    id = entity.id,
                    login = entity.login,
                    displayName = entity.displayName,
                    profileImageUrl = entity.profileImageUrl,
                    description = entity.description,
                    viewerCount = entity.viewerCount.toInt(),
                    isLive = entity.isLive == 1L,
                    gameName = entity.gameName,
                    title = entity.title
                )
            }
        emit(channels)
    }

    override suspend fun getFavoriteChannels(): Flow<List<Channel>> = flow {
        val channels = database.channelQueries.getFavoriteChannels()
            .executeAsList()
            .map { entity ->
                Channel(
                    id = entity.id,
                    login = entity.login,
                    displayName = entity.displayName,
                    profileImageUrl = entity.profileImageUrl,
                    description = entity.description,
                    viewerCount = entity.viewerCount.toInt(),
                    isLive = entity.isLive == 1L,
                    gameName = entity.gameName,
                    title = entity.title
                )
            }
        emit(channels)
    }

    override suspend fun updateFavorite(channelId: String, isFavorite: Boolean) {
        database.channelQueries.updateFavorite(
            isFavorite = if (isFavorite) 1 else 0,
            id = channelId
        )
    }

    // A previous process may have committed just before losing its acknowledgement.
    // Replayed cache rows must never replace a newer copy of the same provider ID.
    internal suspend fun recoverMessages(messages: List<ChatMessage>) {
        database.persistMessages(messages, onlyMissing = true)
    }

    override suspend fun saveMessage(message: ChatMessage) {
        database.persistMessages(listOf(message))
    }

    override suspend fun saveMessages(messages: List<ChatMessage>) {
        database.persistMessages(messages)
    }

    override suspend fun getLocalHistoryForChannel(channelId: String, limit: Long): List<ChatMessage> {
        if (channelId.isBlank()) return emptyList()
        return database.messageQueries.getMessagesByChannel(channelId, limit)
            .executeAsList()
            .map { it.toChatMessage() }
            .reversed()
    }

    override suspend fun getMessagesForChannel(channelId: String, limit: Long): Flow<List<ChatMessage>> = flow {
        val messages = database.messageQueries.getMessagesByChannel(channelId, limit)
            .executeAsList()
            .map { it.toChatMessage() }
        emit(messages.reversed())
    }

    override suspend fun getLocalHistoryForUser(channelId: String, userId: String, limit: Long): List<ChatMessage> {
        return database.messageQueries.getMessagesByChannelAndUser(channelId, userId, limit)
            .executeAsList()
            .map { it.toChatMessage() }
            .reversed()
    }

    private fun MessageEntity.toChatMessage(): ChatMessage = ChatMessage(
        id = id,
        channelId = if (channelId.startsWith(TAB_PREFIX)) "" else channelId,
        channelName = channelName,
        userId = userId,
        username = username,
        displayName = displayName,
        message = message,
        timestamp = timestamp,
        color = color,
        badges = try {
            Json.decodeFromString(badges)
        } catch (e: Exception) {
            emptyList()
        },
        emotes = try {
            Json.decodeFromString(emotes)
        } catch (e: Exception) {
            emptyList()
        },
        isModerator = isModerator == 1L,
        isSubscriber = isSubscriber == 1L,
        isVip = isVip == 1L,
        isBroadcaster = isBroadcaster == 1L,
        isMention = isMention == 1L,
        isAction = isAction == 1L,
        gifs = try {
            Json.decodeFromString(gifs)
        } catch (e: Exception) {
            emptyList()
        }
    )
}
