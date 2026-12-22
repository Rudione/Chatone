package io.rudione.chatone.util.system

import kotlinx.coroutines.flow.StateFlow

internal actual val appVisible: StateFlow<Boolean> get() = ShownWindows.anyShown
