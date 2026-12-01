package io.rudione.chatone.util.security

class Pkce private constructor(val verifier: String, val challenge: String) {

    override fun toString(): String = "Pkce(challenge=$challenge)"

    companion object {
        private const val VERIFIER_BYTES = 48
        private val VERIFIER = Regex("[A-Za-z0-9._~-]{43,128}")

        fun generate(): Pkce {
            val verifier = Base64Url.encode(PlatformAead.secureRandomBytes(VERIFIER_BYTES))
            return Pkce(verifier, challengeOf(verifier))
        }

        fun challengeOf(verifier: String): String {
            require(VERIFIER.matches(verifier)) { "Invalid PKCE verifier" }
            return Base64Url.encode(Sha256.digest(verifier.encodeToByteArray()))
        }
    }
}
