package io.rudione.chatone.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class AccountRef(val platform: PlatformId, val userId: String) {
    init {
        require(RefKeys.isValidPart(userId, MAX_USER_ID_LENGTH)) { "Invalid account id" }
    }

    @Transient
    val key: String = "${platform.value}${RefKeys.SEPARATOR}$userId"

    companion object {
        const val MAX_USER_ID_LENGTH = 128

        fun fromKey(key: String): AccountRef? {
            val (rawPlatform, userId) = RefKeys.split(key) ?: return null
            val platform = PlatformId.parse(rawPlatform) ?: return null
            if (!RefKeys.isValidPart(userId, MAX_USER_ID_LENGTH)) return null
            return AccountRef(platform, userId)
        }
    }
}
