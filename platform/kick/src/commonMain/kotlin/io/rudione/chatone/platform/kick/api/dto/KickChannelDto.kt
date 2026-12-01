package io.rudione.chatone.platform.kick.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class KickChannelDto(
    val id: Long = 0,
    @SerialName("user_id") val userId: Long = 0,
    val slug: String = "",
    @SerialName("playback_url") val playbackUrl: String? = null,
    val user: KickUserDto? = null,
    val chatroom: KickChatroomDto? = null,
    val livestream: KickLivestreamDto? = null,
    @SerialName("subscriber_badges") val subscriberBadges: List<KickSubscriberBadgeDto> = emptyList()
)

@Serializable
internal data class KickUserDto(
    val id: Long = 0,
    val username: String = "",
    @SerialName("profile_pic") val profilePic: String? = null
)

@Serializable
internal data class KickChatroomDto(
    val id: Long = 0,
    @SerialName("slow_mode") val slowMode: Boolean = false,
    @SerialName("message_interval") val messageInterval: Int = 0,
    @SerialName("followers_mode") val followersMode: Boolean = false,
    @SerialName("following_min_duration") val followingMinDuration: Int = 0,
    @SerialName("subscribers_mode") val subscribersMode: Boolean = false,
    @SerialName("emotes_mode") val emotesMode: Boolean = false
)

@Serializable
internal data class KickLivestreamDto(
    @SerialName("is_live") val isLive: Boolean = false,
    @SerialName("session_title") val sessionTitle: String = "",
    @SerialName("viewer_count") val viewerCount: Int = 0,
    @SerialName("start_time") val startTime: String? = null,
    val categories: List<KickCategoryDto> = emptyList()
)

@Serializable
internal data class KickCategoryDto(val name: String = "")

@Serializable
internal data class KickSubscriberBadgeDto(
    val months: Int = 0,
    @SerialName("badge_image") val badgeImage: KickImageDto? = null
)

@Serializable
internal data class KickImageDto(val src: String = "")
