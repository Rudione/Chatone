package io.rudione.chatone.data.auth

import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.util.security.AEAD_NONCE_BYTES
import io.rudione.chatone.util.security.AEAD_TAG_BYTES
import io.rudione.chatone.util.security.Base64Url
import io.rudione.chatone.util.security.PlatformAead

class PlatformLoginReply(
    val code: String,
    val state: String,
    val redirectUri: String
) {
    override fun toString(): String = "PlatformLoginReply(redirectUri=$redirectUri)"
}

object PlatformLoginPayload {
    const val PREFIX = "chatone2."
    private const val AAD_BASE = "chatone-platform-login-v1:"
    private const val MAX_PAYLOAD_CHARS = 4_096
    private const val VERSION = "1"
    private val CODE = Regex("[A-Za-z0-9._~-]{8,1024}")
    private val STATE = Regex("[0-9a-f]{32}")
    private val REDIRECT = Regex("https://[a-z0-9.-]{3,64}/auth/[a-z]{2,16}")

    fun decode(raw: String, key: ByteArray?, platform: PlatformId): PlatformLoginReply? {
        val payload = raw.trim()
        if (key == null || key.isEmpty() || payload.length > MAX_PAYLOAD_CHARS || !payload.startsWith(PREFIX)) return null
        val parts = payload.removePrefix(PREFIX).split('.')
        if (parts.size != 2) return null
        val nonce = Base64Url.decodeOrNull(parts[0])?.takeIf { it.size == AEAD_NONCE_BYTES } ?: return null
        val sealed = Base64Url.decodeOrNull(parts[1])?.takeIf { it.size > AEAD_TAG_BYTES } ?: return null
        val opened = PlatformAead.aesGcmOpen(key, nonce, sealed, (AAD_BASE + platform.value).encodeToByteArray()) ?: return null
        val fields = opened.decodeToString().split(';').mapNotNull { part ->
            val separator = part.indexOf('=')
            if (separator <= 0) null else part.substring(0, separator) to part.substring(separator + 1)
        }.toMap()
        if (fields["v"] != VERSION) return null
        val code = fields["code"]?.takeIf(CODE::matches) ?: return null
        val state = fields["state"]?.takeIf(STATE::matches) ?: return null
        val redirect = fields["redirect"]?.takeIf(REDIRECT::matches) ?: return null
        return PlatformLoginReply(code, state, redirect)
    }
}
