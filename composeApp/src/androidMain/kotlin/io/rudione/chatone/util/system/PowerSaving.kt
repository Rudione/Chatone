package io.rudione.chatone.util.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

fun Context.isSavingPower(): Boolean {
    val manager = powerManager() ?: return false
    return manager.isPowerSaveMode || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && manager.isHot()
}

fun Context.savingPower(): Flow<Boolean> {
    val manager = powerManager() ?: return flowOf(false)
    return combine(batterySaver(manager), overheating(manager)) { saver, hot -> saver || hot }.distinctUntilChanged()
}

private fun Context.batterySaver(manager: PowerManager): Flow<Boolean> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(manager.isPowerSaveMode)
        }
    }
    ContextCompat.registerReceiver(
        this@batterySaver,
        receiver,
        IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
        ContextCompat.RECEIVER_NOT_EXPORTED
    )
    trySend(manager.isPowerSaveMode)
    awaitClose { unregisterReceiver(receiver) }
}

private fun overheating(manager: PowerManager): Flow<Boolean> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return flowOf(false)
    return callbackFlow {
        val listener = PowerManager.OnThermalStatusChangedListener { status -> trySend(status.isHot()) }
        manager.addThermalStatusListener(listener)
        trySend(manager.isHot())
        awaitClose { manager.removeThermalStatusListener(listener) }
    }
}

private fun Context.powerManager(): PowerManager? = getSystemService(PowerManager::class.java)

@RequiresApi(Build.VERSION_CODES.Q)
private fun PowerManager.isHot(): Boolean = currentThermalStatus.isHot()

@RequiresApi(Build.VERSION_CODES.Q)
private fun Int.isHot(): Boolean = this >= PowerManager.THERMAL_STATUS_MODERATE
