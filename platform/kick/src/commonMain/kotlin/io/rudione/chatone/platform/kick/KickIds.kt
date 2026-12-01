package io.rudione.chatone.platform.kick

object KickIds {
    private const val PREFIX = "kick:"

    internal val MESSAGE_ID = Regex("[A-Za-z0-9-]{1,64}")

    fun user(id: Long): String = PREFIX + id

    fun parseUser(prefixed: String): Long? =
        prefixed.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.toLongOrNull()?.takeIf { it > 0 }
}
