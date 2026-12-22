package io.rudione.chatone

import android.os.Build
import android.os.SystemClock
import android.view.Window

internal class IdleRefreshRate(private val window: Window) {

    private var lastInteractionAt = 0L
    private var waiting = false
    private var idle = false
    private var saving = false

    private val settle = object : Runnable {
        override fun run() {
            val left = lastInteractionAt + IDLE_AFTER_MS - SystemClock.uptimeMillis()
            if (left > 0) {
                window.decorView.postDelayed(this, left)
                return
            }
            waiting = false
            idle = true
            request(calmRate())
        }
    }

    fun onInteraction() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        lastInteractionAt = SystemClock.uptimeMillis()
        idle = false
        if (waiting) return
        waiting = true
        request(NO_PREFERENCE)
        window.decorView.postDelayed(settle, IDLE_AFTER_MS)
    }

    fun onFocusChanged(focused: Boolean) {
        if (focused) return onInteraction()
        stop()
        idle = false
        request(NO_PREFERENCE)
    }

    fun onSavingChanged(enabled: Boolean) {
        if (saving == enabled) return
        saving = enabled
        if (idle) request(calmRate())
    }

    fun stop() {
        window.decorView.removeCallbacks(settle)
        waiting = false
    }

    private fun calmRate(): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return NO_PREFERENCE
        val mode = window.decorView.display?.mode ?: return NO_PREFERENCE
        return calmRateOf(
            rates = mode.alternativeRefreshRates.toList() + mode.refreshRate,
            anyRateAllowed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            saving = saving
        ) ?: NO_PREFERENCE
    }

    private fun request(rate: Float) {
        val attributes = window.attributes
        if (attributes.preferredRefreshRate == rate) return
        attributes.preferredRefreshRate = rate
        window.attributes = attributes
    }

    private companion object {
        const val IDLE_AFTER_MS = 3_000L
        const val NO_PREFERENCE = 0f
    }
}

internal fun calmRateOf(rates: List<Float>, anyRateAllowed: Boolean, saving: Boolean): Float? {
    if (saving && anyRateAllowed) return SAVING_RATE
    if (rates.none { it > CALM_RANGE.endInclusive }) return null
    return rates.firstOrNull { it in CALM_RANGE } ?: CALM_RATE.takeIf { anyRateAllowed }
}

private const val CALM_RATE = 60f
private const val SAVING_RATE = 30f
private val CALM_RANGE = 59f..61f
