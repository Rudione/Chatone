package io.rudione.chatone.data.repository

import io.rudione.chatone.data.remote.AccountBadge
import io.rudione.chatone.data.remote.BadgeHqClient
import io.rudione.chatone.data.remote.BadgeTrackerClient
import io.rudione.chatone.domain.laboratory.badges.AvailableBadge
import io.rudione.chatone.domain.laboratory.badges.BadgeCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

interface AvailableBadgesGateway {
    suspend fun load(force: Boolean = false): List<AvailableBadge>?
}

class AvailableBadgesRepository(
    private val tracker: BadgeTrackerClient,
    private val badgeHq: BadgeHqClient,
    private val sessions: ViewerSessionProvider,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) : AvailableBadgesGateway {

    private val lock = Mutex()
    private var cached: List<AvailableBadge>? = null
    private var fetchedAtMs = 0L

    override suspend fun load(force: Boolean): List<AvailableBadge>? = lock.withLock {
        val fresh = cached?.takeIf { !force && now() - fetchedAtMs < CACHE_MS }
        if (fresh != null) return@withLock fresh
        val loaded = coroutineScope {
            val badges = async { tracker.availableBadges() }
            val owned = async { ownedKeys() }
            badges.await()?.let { BadgeCatalog.withOwned(it, owned.await()) }
        } ?: return@withLock cached
        cached = loaded
        fetchedAtMs = now()
        loaded
    }

    private suspend fun ownedKeys(): Set<String> {
        val login = sessions.current()?.login?.takeIf { it.isNotBlank() } ?: return emptySet()
        return badgeHq.accountBadges(login).orEmpty().mapNotNullTo(HashSet(), ::twitchKey)
    }

    private fun twitchKey(badge: AccountBadge): String? {
        val raw = badge.key.removePrefix(TWITCH_PREFIX).takeIf { badge.key.startsWith(TWITCH_PREFIX) } ?: return null
        val split = raw.lastIndexOf('_').takeIf { it > 0 } ?: return null
        return raw.substring(0, split) + "/" + raw.substring(split + 1)
    }

    private companion object {
        const val CACHE_MS = 5L * 60_000L
        const val TWITCH_PREFIX = "tw_"
    }
}
