package io.rudione.chatone.di

import io.rudione.chatone.presentation.media.AndroidMediaPlaybackFactory
import io.rudione.chatone.domain.media.MediaPlaybackFactory
import io.rudione.chatone.domain.stream.StreamPlaybackEngineFactory
import io.rudione.chatone.presentation.stream.AndroidStreamPlaybackEngineFactory
import io.rudione.chatone.presentation.stream.StreamMediaSessions
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module
import io.rudione.chatone.data.download.AndroidDownloadKeeper
import io.rudione.chatone.data.download.AndroidMediaRemuxer
import io.rudione.chatone.data.download.DownloadPlatform
import java.io.File

private const val DOWNLOADS_FOLDER = "downloads"

@OptIn(UnstableApi::class)
actual val platformStreamModule: Module = module {
    single { StreamMediaSessions(androidContext()) }
    single<MediaPlaybackFactory> { AndroidMediaPlaybackFactory(androidContext()) }
    single {
        val context = androidContext()
        val root = File(context.getExternalFilesDir(null) ?: context.filesDir, DOWNLOADS_FOLDER)
        DownloadPlatform(rootDirectory = root.absolutePath, keeper = AndroidDownloadKeeper(context), remuxer = AndroidMediaRemuxer())
    }
    single<StreamPlaybackEngineFactory> {
        AndroidStreamPlaybackEngineFactory(
            context = androidContext(),
            accountManager = get(),
            adBreakSource = get(),
            sessions = get()
        )
    }
}
