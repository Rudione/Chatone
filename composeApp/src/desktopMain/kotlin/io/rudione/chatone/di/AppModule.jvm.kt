package io.rudione.chatone.di

import io.rudione.chatone.data.local.DatabaseDriverFactory
import app.cash.sqldelight.db.SqlDriver
import io.rudione.chatone.data.local.ChatoneDatabase
import org.koin.dsl.onClose
import io.rudione.chatone.util.media.DesktopWallpaperLoader
import io.rudione.chatone.util.media.WallpaperLoader
import org.koin.core.module.Module
import org.koin.dsl.module

actual val databaseModule: Module = module {
    single { DatabaseDriverFactory() }
    single<SqlDriver> { get<DatabaseDriverFactory>().createDriver() } onClose { it?.close() }
    single { ChatoneDatabase(get<SqlDriver>()) }
    single<WallpaperLoader> { DesktopWallpaperLoader() }
}
