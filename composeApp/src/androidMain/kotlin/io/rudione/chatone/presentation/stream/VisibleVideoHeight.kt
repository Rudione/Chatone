package io.rudione.chatone.presentation.stream

import android.content.Context
import android.content.pm.PackageManager
import android.view.View
import io.rudione.chatone.util.system.savingPower
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
internal class VisibleVideoHeight(context: Context, onChange: (Int) -> Unit) {

    private val scope = MainScope()
    private val output = MutableStateFlow<View?>(null)

    init {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)) limitTo(context, onChange)
    }

    private fun limitTo(context: Context, onChange: (Int) -> Unit) {
        scope.launch {
            var applied = 0
            combine(output.flatMapLatest { it?.heights() ?: emptyFlow() }, context.savingPower()) { height, saving ->
                if (saving) height.coerceAtMost(SAVING_HEIGHT) else height
            }.distinctUntilChanged().collectLatest { height ->
                if (height < applied) delay(SHRINK_DELAY_MS)
                applied = height
                onChange(height)
            }
        }
    }

    fun follow(view: View?) {
        output.value = view
    }

    fun release() = scope.cancel()

    private companion object {
        const val SHRINK_DELAY_MS = 5_000L
        const val SAVING_HEIGHT = 720
    }
}

private fun View.heights(): Flow<Int> = callbackFlow {
    val listener = View.OnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
        if (bottom > top) trySend(bottom - top)
    }
    addOnLayoutChangeListener(listener)
    if (height > 0) trySend(height)
    awaitClose { removeOnLayoutChangeListener(listener) }
}.conflate()
