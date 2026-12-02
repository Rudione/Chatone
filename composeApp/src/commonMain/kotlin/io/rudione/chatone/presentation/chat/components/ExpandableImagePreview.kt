package io.rudione.chatone.presentation.chat.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.rudione.chatone.presentation.components.ImagePreviewExpandButton
import io.rudione.chatone.presentation.components.LocalImagePreviewController
import io.rudione.chatone.presentation.components.LocalStreamerPrivacy
import io.rudione.chatone.presentation.components.privacy.PrivacyVeil

@Composable
internal fun ExpandableImagePreview(
    imageUrl: String,
    description: String,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    obscured: Boolean = false,
    onReveal: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val controller = LocalImagePreviewController.current
    var painter by remember(imageUrl) { mutableStateOf<Painter?>(null) }
    val coordinates = remember(imageUrl) { PreviewCoordinates() }
    val hidden = controller?.isSource(coordinates.value) == true
    val open = {
        painter?.let { controller?.open(imageUrl, description, it, coordinates.value) }
        Unit
    }
    val veiled = obscured || LocalStreamerPrivacy.current.linkPreviewsBlurred
    var revealedByUser by remember(veiled) { mutableStateOf(false) }
    PrivacyVeil(
        veiled = veiled,
        modifier = modifier.graphicsLayer { alpha = if (hidden) 0f else 1f },
        onReveal = {
            revealedByUser = true
            onReveal?.invoke()
        }
    ) {
        Box(
            Modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = description,
                modifier = imageModifier.onGloballyPositioned { coordinates.value = it },
                contentScale = contentScale,
                onSuccess = { painter = it.painter },
                onError = { painter = null }
            )
            if ((!veiled || revealedByUser) && controller != null && painter != null) {
                ImagePreviewExpandButton(open, Modifier.align(Alignment.TopEnd).padding(4.dp))
            }
        }
    }
}

private class PreviewCoordinates {
    var value: LayoutCoordinates? = null
}
