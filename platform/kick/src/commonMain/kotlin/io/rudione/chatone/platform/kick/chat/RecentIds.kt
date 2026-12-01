package io.rudione.chatone.platform.kick.chat

internal class RecentIds(private val capacity: Int) {
    private val order = ArrayDeque<String>(capacity)
    private val ids = HashSet<String>(capacity * 2)

    fun add(id: String): Boolean {
        if (!ids.add(id)) return false
        order.addLast(id)
        if (order.size > capacity) ids.remove(order.removeFirst())
        return true
    }
}
