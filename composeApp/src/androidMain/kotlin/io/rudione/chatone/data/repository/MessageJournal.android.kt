package io.rudione.chatone.data.repository

import android.app.Application
import org.koin.mp.KoinPlatform

internal actual fun pendingMessageDirectory(): String =
    KoinPlatform.getKoin().get<Application>().filesDir.resolve("pending-messages").absolutePath
