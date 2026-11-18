package io.rudione.chatone.data.repository

import io.rudione.chatone.data.remote.HelixApiException
import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.remote.TwitchGqlClient
import io.rudione.chatone.domain.raid.RaidException
import io.rudione.chatone.domain.raid.RaidFailure
import io.rudione.chatone.domain.raid.RaidTarget
import io.rudione.chatone.util.Result
import io.rudione.chatone.util.media.ChannelAvatarCache

data class RaidActor(
    val channelId: String,
    val channelLogin: String,
    val accessToken: String,
    val isBroadcaster: Boolean
)

interface RaidGateway {
    suspend fun findChannel(login: String, accessToken: String): Result<RaidTarget?>
    suspend fun avatarOf(login: String, accessToken: String): String?
    suspend fun isEditor(actor: RaidActor): Result<Boolean>
    suspend fun start(actor: RaidActor, targetId: String): Result<String?>
    suspend fun cancel(actor: RaidActor): Result<Unit>
    suspend fun launchNow(actor: RaidActor): Result<Unit>
}

class RaidRepository(
    private val helix: TwitchApiClient,
    private val gql: TwitchGqlClient,
    private val moderationAuth: ModerationAuthStore
) : RaidGateway {

    override suspend fun findChannel(login: String, accessToken: String): Result<RaidTarget?> =
        when (val r = helix.getUsers(accessToken, logins = listOf(login))) {
            is Result.Success -> Result.Success(
                r.data.data.firstOrNull()?.let { user ->
                    RaidTarget(
                        id = user.id,
                        login = user.login,
                        displayName = user.displayName,
                        avatarUrl = user.profileImageUrl.takeIf { it.isNotBlank() }
                    )
                }
            )
            is Result.Error -> r
            Result.Loading -> Result.Error(IllegalStateException("Channel lookup did not finish"))
        }

    override suspend fun avatarOf(login: String, accessToken: String): String? =
        ChannelAvatarCache.fetch(helix, accessToken, login)

    override suspend fun isEditor(actor: RaidActor): Result<Boolean> =
        gql.isChannelEditor(actor.channelLogin, actor.channelId, gqlToken(actor))

    override suspend fun start(actor: RaidActor, targetId: String): Result<String?> {
        if (actor.isBroadcaster && helix.startRaid(actor.accessToken, actor.channelId, targetId).isSuccess) {
            return Result.Success(null)
        }
        return gql.createRaid(actor.channelId, targetId, gqlToken(actor)).classified()
    }

    override suspend fun cancel(actor: RaidActor): Result<Unit> {
        if (actor.isBroadcaster) {
            val helixResult = helix.cancelRaid(actor.accessToken, actor.channelId)
            if (helixResult.isSuccess) return helixResult
            if ((helixResult.exceptionOrNull() as? HelixApiException)?.status == HTTP_NOT_FOUND) {
                return Result.Error(RaidException(RaidFailure.NO_ACTIVE_RAID, helixResult.exceptionOrNull()?.message))
            }
        }
        return gql.cancelRaidGql(actor.channelId, gqlToken(actor)).classified()
    }

    override suspend fun launchNow(actor: RaidActor): Result<Unit> =
        gql.goRaidNow(actor.channelId, gqlToken(actor)).classified()

    private fun gqlToken(actor: RaidActor): String = moderationAuth.resolveToken(actor.accessToken)

    private fun <T> Result<T>.classified(): Result<T> =
        if (this is Result.Error) Result.Error(RaidException(classify(exception.message), exception.message)) else this

    private companion object {
        const val HTTP_NOT_FOUND = 404

        fun classify(message: String?): RaidFailure {
            val code = message?.uppercase().orEmpty()
            return when {
                code.contains("TARGET") && (code.contains("SETTING") || code.contains("NOT_ALLOW")) ->
                    RaidFailure.TARGET_RESTRICTED
                code.contains("YOURSELF") || code.contains("SELF_RAID") -> RaidFailure.SELF_RAID
                code.contains("NO_ACTIVE_RAID") || code.contains("NO_RAID") || code.contains("NO RAID") ->
                    RaidFailure.NO_ACTIVE_RAID
                listOf("EDITOR", "NOT_AUTHORIZED", "NOT AUTHORIZED", "UNAUTHORIZED", "FORBIDDEN", "PERMISSION")
                    .any(code::contains) -> RaidFailure.NO_ACCESS
                else -> RaidFailure.UNKNOWN
            }
        }
    }
}
