package io.rudione.chatone.presentation.media

import androidx.compose.runtime.Immutable
import io.rudione.chatone.domain.media.MediaKind

@Immutable
sealed interface MediaViewerTarget {
    val key: String

    data class Remote(val kind: MediaKind, val id: String, val startSeconds: Int) : MediaViewerTarget {
        override val key: String get() = "media_${kind.name}_$id"
    }

    data class Offline(val downloadId: String) : MediaViewerTarget {
        override val key: String get() = "media_offline_$downloadId"
    }
}
