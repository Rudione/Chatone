package io.rudione.chatone.presentation.text

import androidx.compose.runtime.Composable
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_days
import chatone.composeapp.generated.resources.lab_hours_minutes
import chatone.composeapp.generated.resources.lab_minutes
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun minutesLabel(minutes: Int): String = if (minutes < 60) {
    stringResource(Res.string.lab_minutes, minutes.coerceAtLeast(0))
} else {
    stringResource(Res.string.lab_hours_minutes, minutes / 60, minutes % 60)
}

@Composable
internal fun timeLeftLabel(endsAtMs: Long, nowMs: Long): String? {
    if (endsAtMs <= 0L) return null
    val minutes = ((endsAtMs - nowMs) / 60_000L).coerceAtLeast(0L)
    return if (minutes >= 48 * 60) stringResource(Res.string.drops_days, (minutes / (24 * 60)).toInt())
    else minutesLabel(minutes.toInt())
}

internal fun shortDateTime(epochMs: Long): String {
    val local = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    fun two(value: Int) = value.toString().padStart(2, '0')
    return "${two(local.day)}.${two(local.month.ordinal + 1)} ${two(local.hour)}:${two(local.minute)}"
}
