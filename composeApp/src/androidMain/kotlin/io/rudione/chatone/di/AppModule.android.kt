package io.rudione.chatone.di

import io.rudione.chatone.data.local.DatabaseDriverFactory
import io.rudione.chatone.data.local.ChatoneDatabase
import io.rudione.chatone.data.local.DatabaseStartup
import io.rudione.chatone.data.local.createDatabase
import io.rudione.chatone.util.media.AndroidWallpaperLoader
import io.rudione.chatone.util.media.WallpaperLoader
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual val databaseModule: Module = module {
    single { DatabaseDriverFactory(androidContext()) }
    single { createDatabase(get()) }
    single {
        DatabaseStartup {
            withContext(Dispatchers.IO) {
                // The driver opens lazily. Force upgrade before starting any repository collectors.
                get<ChatoneDatabase>().messageQueries.getMessagesByChannel("", 0L).executeAsList()
            }
        }
    }
    single<WallpaperLoader> { AndroidWallpaperLoader() }
}
