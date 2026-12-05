package io.rudione.chatone.data.remote

data class RecentMessagesProvider(val name: String, private val baseUrl: String) {
    fun urlFor(channel: String): String = "$baseUrl/$channel"

    companion object {
        val Robotty = RecentMessagesProvider("robotty", "https://recent-messages.robotty.de/api/v2/recent-messages")
        val Zonian = RecentMessagesProvider("zonian", "https://logs.zonian.dev/rm")
        val Zneix = RecentMessagesProvider("zneix", "https://recent-messages.zneix.eu/api/v2/recent-messages")

        val defaults: List<RecentMessagesProvider> = listOf(Robotty, Zonian, Zneix)
    }
}
