package io.rudione.chatone.domain.platform

sealed interface PlatformOutcome<out T> {
    data class Success<out T>(val value: T) : PlatformOutcome<T>
    data class Failure(val failure: PlatformFailure) : PlatformOutcome<Nothing>
}

fun <T> PlatformOutcome<T>.getOrNull(): T? = (this as? PlatformOutcome.Success)?.value

fun PlatformOutcome<*>.failureOrNull(): PlatformFailure? = (this as? PlatformOutcome.Failure)?.failure

inline fun <T, R> PlatformOutcome<T>.map(transform: (T) -> R): PlatformOutcome<R> = when (this) {
    is PlatformOutcome.Success -> PlatformOutcome.Success(transform(value))
    is PlatformOutcome.Failure -> this
}
