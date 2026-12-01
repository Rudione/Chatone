package io.rudione.chatone.platform.kick.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class KickTokenDto(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("refresh_token") val refreshToken: String = "",
    @SerialName("expires_in") val expiresIn: Long = 0,
    val scope: String = ""
) {
    override fun toString(): String = "KickTokenDto(expiresIn=$expiresIn)"
}

@Serializable
internal data class KickUsersDto(val data: List<KickApiUserDto> = emptyList())

@Serializable
internal data class KickApiUserDto(
    @SerialName("user_id") val userId: Long = 0,
    val name: String = "",
    @SerialName("profile_picture") val profilePicture: String? = null
)
