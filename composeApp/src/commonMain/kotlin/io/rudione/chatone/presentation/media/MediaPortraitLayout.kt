package io.rudione.chatone.presentation.media

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.rudione.chatone.presentation.components.StatusBarOverDarkContent
import io.rudione.chatone.presentation.stream.ambient.AmbientEdge
import io.rudione.chatone.presentation.stream.ambient.AmbientGlow
import io.rudione.chatone.presentation.stream.ambient.AmbientInsetStrip
import io.rudione.chatone.presentation.stream.ambient.StreamAmbience

@Composable
internal fun MediaPortraitLayout(
    topInset: Dp,
    ambience: StreamAmbience?,
    headerVisible: Boolean,
    frame: @Composable (Modifier, @Composable BoxScope.() -> Unit) -> Unit,
    header: @Composable (Modifier) -> Unit,
    chat: (@Composable (Modifier) -> Unit)?
) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.zIndex(1f)) {
            Column {
                if (ambience != null && topInset > 0.dp) {
                    StatusBarOverDarkContent()
                    AmbientInsetStrip(
                        ambience = ambience,
                        videoSide = AmbientEdge.TOP,
                        modifier = Modifier.fillMaxWidth().height(topInset)
                    )
                } else {
                    Spacer(Modifier.height(topInset))
                }
                frame(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {}
            }
            if (ambience != null) {
                AmbientGlow(
                    ambience = ambience,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(GlowHeight)
                        .offset { IntOffset(0, GlowHeight.roundToPx()) }
                )
            }
        }
        AnimatedVisibility(
            visible = headerVisible,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            header(Modifier.fillMaxWidth())
        }
        chat?.invoke(Modifier.weight(1f).fillMaxWidth())
    }
}

private val GlowHeight = 96.dp
