package io.rudione.chatone

import android.app.Application
import io.rudione.chatone.data.local.DatabaseStartup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import io.rudione.chatone.di.androidNotificationModule
import io.rudione.chatone.di.appModules
import io.rudione.chatone.di.startAndroidNotificationServices
import io.rudione.chatone.presentation.notifications.startNotificationServices
import io.rudione.chatone.util.media.AppImageLoaderInstaller
import io.rudione.chatone.util.media.ImageMemoryTrimmer
import io.rudione.chatone.util.system.AndroidNotifier
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.Koin

class ChatoneApplication : Application() {
    private val processScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var koin: Koin
    internal val startup: DatabaseStartup get() = koin.get()

    override fun onCreate() {
        super.onCreate()
        koin = startKoin {
            androidContext(this@ChatoneApplication)
            modules(appModules() + androidNotificationModule)
        }.koin
        koin.get<AppImageLoaderInstaller>().install()
        registerComponentCallbacks(ImageMemoryTrimmer(this))
        AndroidNotifier.ensureChannels(this)
        openDatabase()
    }

    internal fun openDatabase() {
        processScope.launch {
            if (!startup.open()) return@launch
            koin.startNotificationServices()
            koin.startAndroidNotificationServices()
        }
    }
}
