package io.rudione.chatone

import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.database_open_failed
import chatone.composeapp.generated.resources.retry
import io.rudione.chatone.data.local.ChatoneDatabase
import io.rudione.chatone.data.local.DatabaseStartup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import io.rudione.chatone.presentation.feedback.IosControlFeedback
import io.rudione.chatone.di.appModules
import io.rudione.chatone.di.lowLatencyPlayerModule
import io.rudione.chatone.presentation.notifications.startNotificationServices
import io.rudione.chatone.presentation.stream.lowlatency.LowLatencyPlayerProvider
import io.rudione.chatone.presentation.system.VideoAwareHostController
import io.rudione.chatone.util.media.AppImageLoaderInstaller
import io.rudione.chatone.util.system.IosNotificationRouter
import io.rudione.chatone.util.system.NotificationAccess
import io.rudione.chatone.util.system.observeAppForeground
import org.koin.core.context.startKoin
import platform.UIKit.UIViewController
import io.rudione.chatone.presentation.liveactivity.IosLiveEventBridge

fun MainViewController(lowLatencyPlayers: LowLatencyPlayerProvider?): UIViewController {
    val koin = startKoin {
        modules(appModules() + listOfNotNull(lowLatencyPlayers?.let(::lowLatencyPlayerModule)))
    }.koin
    koin.get<AppImageLoaderInstaller>().install()
    observeAppForeground(onBecameActive = NotificationAccess::refresh)
    IosNotificationRouter.install()
    val startup = DatabaseStartup {
        withContext(Dispatchers.Default) {
            koin.get<ChatoneDatabase>().messageQueries.getMessagesByChannel("", 0L).executeAsList()
        }
    }
    return VideoAwareHostController(
        ComposeUIViewController {
            val state by startup.state.collectAsState()
            var attempt by remember { mutableIntStateOf(0) }
            LaunchedEffect(attempt) {
                if (startup.open()) {
                    koin.startNotificationServices()
                    IosLiveEventBridge.install(koin.get(), koin.get(), koin.get(), koin.get())
                }
            }
            if (state == DatabaseStartup.State.Ready) {
                IosControlFeedback { App() }
            } else {
                Surface {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        if (state == DatabaseStartup.State.Failed) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(Res.string.database_open_failed))
                                Button(onClick = { attempt++ }) { Text(stringResource(Res.string.retry)) }
                            }
                        } else {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    )
}
