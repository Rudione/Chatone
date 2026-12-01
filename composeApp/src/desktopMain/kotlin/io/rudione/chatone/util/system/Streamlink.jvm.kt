package io.rudione.chatone.util.system

import io.github.aakira.napier.Napier
import java.io.File
import java.awt.Desktop
import java.net.URI

private val TWITCH_LOGIN = Regex("^[A-Za-z0-9_]{1,25}$")
private val KICK_SLUG = Regex("^[a-z0-9][a-z0-9_-]{0,29}$")
private const val KICK_PREFIX = "kick:"

private fun streamlinkUrl(channelKey: String): String? = when {
    TWITCH_LOGIN.matches(channelKey) -> "https://twitch.tv/$channelKey"
    channelKey.startsWith(KICK_PREFIX) -> channelKey.removePrefix(KICK_PREFIX).takeIf(KICK_SLUG::matches)?.let { "https://kick.com/$it" }
    else -> null
}
private val STREAM_QUALITY = Regex("^[A-Za-z0-9_,.\\-]{1,32}$")

private fun streamlinkCommand(): String? {
    val isWindows = System.getProperty("os.name", "").lowercase().contains("win")
    if (!isWindows) return "streamlink"
    val pathDirs = System.getenv("PATH").orEmpty().split(';')
    for (dir in pathDirs) {
        val trimmed = dir.trim().removeSurrounding("\"")
        if (trimmed.isEmpty()) continue
        val candidate = File(trimmed, "streamlink.exe")
        if (candidate.isAbsolute && candidate.isFile) return candidate.absolutePath
    }
    return null
}

actual fun openInStreamlink(channelLogin: String, quality: String) {
    val url = streamlinkUrl(channelLogin)
    if (url == null) {
        Napier.w("Refusing to launch streamlink for an unsupported channel", tag = "Streamlink")
        return
    }
    val safeQuality = quality.takeIf { STREAM_QUALITY.matches(it) } ?: "best"

    try {
        val command = streamlinkCommand()
            ?: throw IllegalStateException("streamlink not found on PATH")
        ProcessBuilder(command, url, safeQuality)
            .redirectErrorStream(true)
            .start()
        notifySystem("Chatone", "Открываю $channelLogin в плеере ($safeQuality)…")
    } catch (e: Exception) {

        Napier.w("streamlink launch failed: ${e.message}", tag = "Streamlink")
        notifySystem("Chatone", "streamlink не найден — открываю в браузере")
        try {
            Desktop.getDesktop().browse(URI(url))
        } catch (_: Exception) {
        }
    }
}
