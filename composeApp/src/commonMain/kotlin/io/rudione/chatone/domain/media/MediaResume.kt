package io.rudione.chatone.domain.media

interface MediaResume {
    fun position(key: String): Int?

    fun remember(key: String, positionSeconds: Int, durationSeconds: Int)
}

object MediaResumePolicy {
    const val MIN_SECONDS = 30
    const val END_MARGIN_SECONDS = 45

    fun worthKeeping(positionSeconds: Int, durationSeconds: Int): Boolean =
        positionSeconds >= MIN_SECONDS && (durationSeconds <= 0 || positionSeconds <= durationSeconds - END_MARGIN_SECONDS)
}
