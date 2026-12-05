package io.rudione.chatone.presentation.components.expressive.fab

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

@Immutable
internal data class FabMenuItem(
    val key: String,
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit
)
