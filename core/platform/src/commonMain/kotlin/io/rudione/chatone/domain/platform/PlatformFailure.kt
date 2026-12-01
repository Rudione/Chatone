package io.rudione.chatone.domain.platform

sealed interface PlatformFailure {
    data object Network : PlatformFailure
    data object NotFound : PlatformFailure
    data object Unauthorized : PlatformFailure
    data object Forbidden : PlatformFailure
    data class RateLimited(val retryAfterMs: Long?) : PlatformFailure
    data object Unsupported : PlatformFailure
    data object InvalidInput : PlatformFailure
    data class Unexpected(val code: String) : PlatformFailure
}
