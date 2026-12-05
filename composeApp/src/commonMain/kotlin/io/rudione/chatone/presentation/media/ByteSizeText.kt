package io.rudione.chatone.presentation.media

import androidx.compose.runtime.Composable
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.size_gb
import chatone.composeapp.generated.resources.size_kb
import chatone.composeapp.generated.resources.size_mb
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.round

@Composable
internal fun byteSizeText(bytes: Long): String {
    val value = bytes.coerceAtLeast(0L).toDouble()
    return when {
        value < MB -> stringResource(Res.string.size_kb, oneDecimal(value / KB))
        value < GB -> stringResource(Res.string.size_mb, oneDecimal(value / MB))
        else -> stringResource(Res.string.size_gb, oneDecimal(value / GB))
    }
}

private fun oneDecimal(value: Double): String {
    val tenths = round(value * 10).toLong()
    return if (tenths % 10 == 0L) "${tenths / 10}" else "${tenths / 10}.${abs(tenths % 10)}"
}

private const val KB = 1024.0
private const val MB = KB * 1024
private const val GB = MB * 1024
