package io.rudione.chatone.presentation.chat.drops

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.rudione.chatone.presentation.components.insetBottom

@Composable
internal fun BoxScope.DropRewardPopupHost(
    notice: DropNotice?,
    bottomInsetPx: () -> Int,
    onClaim: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val last = remember { arrayOfNulls<DropNotice>(1) }
    if (notice != null) last[0] = notice
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(8f)
            .insetBottom(bottomInsetPx)
    ) {
        AnimatedVisibility(
            visible = notice?.popupVisible == true,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            enter = fadeIn(tween(180)) +
                scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), initialScale = 0.9f) +
                slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 },
            exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.95f)
        ) {
            last[0]?.let { current ->
                DropRewardCard(
                    notice = current,
                    onClaim = { onClaim(current.event.dropId) },
                    onDismiss = onDismiss
                )
            }
        }
    }
}
