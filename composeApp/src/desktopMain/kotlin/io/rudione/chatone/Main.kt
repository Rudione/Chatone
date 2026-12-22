package io.rudione.chatone

import chatone.composeapp.generated.resources.icon
import io.rudione.chatone.presentation.components.PopupPortalHost
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.LocalWindowExceptionHandlerFactory
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.update_available_title
import io.rudione.chatone.util.settings.appSettings
import io.rudione.chatone.util.system.DesktopReset
import java.nio.file.Path
import java.util.prefs.Preferences
import javax.swing.JOptionPane
import io.rudione.chatone.di.appModules
import io.rudione.chatone.presentation.settings.SettingsViewModel
import io.rudione.chatone.presentation.theme.ChatoneTheme
import io.rudione.chatone.presentation.window.AppWindowLayer
import io.rudione.chatone.presentation.window.AppWindowLayerEffect
import io.rudione.chatone.presentation.window.ChatoneTitleBar
import io.rudione.chatone.presentation.window.DesktopTitleBarActions
import io.rudione.chatone.presentation.window.ChatoneWindowExceptionHandlerFactory
import io.rudione.chatone.presentation.window.RegisterAppWindow
import io.rudione.chatone.presentation.window.UpdateAvailableOverlay
import io.rudione.chatone.presentation.window.MIN_CHAT_WINDOW_HEIGHT
import io.rudione.chatone.presentation.window.NATIVE_WINDOW_BG
import io.rudione.chatone.presentation.window.applyMinimumSize
import io.rudione.chatone.presentation.window.isWindowsOs
import io.rudione.chatone.presentation.window.TitleBarState
import io.rudione.chatone.presentation.window.resolveTitleBar
import io.rudione.chatone.presentation.window.useCustomTitleBar
import io.rudione.chatone.data.repository.AccountManager
import io.rudione.chatone.data.repository.MessagePersistenceQueue
import io.rudione.chatone.util.emote.AnimatedEmoteProxy
import io.rudione.chatone.util.media.AppImageLoaderInstaller
import io.rudione.chatone.util.system.AutoUpdater
import io.rudione.chatone.util.system.DesktopMainWindow
import io.rudione.chatone.util.system.GlobalKeyDispatcher
import io.rudione.chatone.util.system.WindowsTitleBar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.rudione.chatone.presentation.notifications.startNotificationServices
import org.koin.core.context.startKoin
import io.rudione.chatone.data.repository.StreamerModeAutomation
import kotlin.time.Duration.Companion.milliseconds
import io.rudione.chatone.util.system.DesktopTrayHolder
import java.awt.Frame
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

private const val WIN_X = "win_x"
private const val WIN_Y = "win_y"
private const val WIN_W = "win_w"
private const val WIN_H = "win_h"
private const val WIN_MAX = "win_maximized"

@OptIn(FlowPreview::class, ExperimentalComposeUiApi::class)
fun main() {
    System.setProperty("apple.awt.application.appearance", "system")
    System.setProperty("apple.awt.application.name", "Chatone")

    System.setProperty("http.maxConnections", "64")
    System.setProperty("jdk.httpclient.connectionPoolSize", "64")

    try {
        DesktopReset.complete(Preferences.userRoot(), Path.of(System.getProperty("user.home")))
    } catch (_: Exception) {
        val message = if (java.util.Locale.getDefault().language == "ru") {
            "Не удалось завершить сброс данных. Закройте остальные окна Chatone и запустите приложение снова."
        } else {
            "Could not finish resetting data. Close other Chatone windows and start the app again."
        }
        JOptionPane.showMessageDialog(null, message, "Chatone", JOptionPane.ERROR_MESSAGE)
        return
    }

    val koin = startKoin {
        modules(appModules())
    }.koin

    koin.get<AppImageLoaderInstaller>().install()
    val accountManager = koin.get<AccountManager>()
    AnimatedEmoteProxy.setProvider { accountManager.activeProxy.value }
    koin.startNotificationServices()
    koin.get<StreamerModeAutomation>().start()

    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        delay(3000)
        runCatching { AutoUpdater.checkForUpdates() }
    }

    application {
        val settings = remember { appSettings() }
        val closeScope = rememberCoroutineScope()
        var closing by remember { mutableStateOf(false) }
        val requestAppExit: () -> Unit = {
            if (!closing) {
                closing = true
                closeScope.launch {
                    try {
                        withTimeoutOrNull(2_000L) { koin.get<MessagePersistenceQueue>().closeAndDrain() }
                    } finally {
                        exitApplication()
                    }
                }
            }
        }

        val savedX = settings.getFloatOrNull(WIN_X)
        val savedY = settings.getFloatOrNull(WIN_Y)
        val savedW = settings.getFloat(WIN_W, 800f)
        val savedH = settings.getFloat(WIN_H, 900f)
        val savedMaximized = settings.getBoolean(WIN_MAX, false)

        val windowState = rememberWindowState(
            width = savedW.dp,
            height = savedH.dp,
            position = if (savedX != null && savedY != null)
                WindowPosition(savedX.dp, savedY.dp)
            else
                WindowPosition.PlatformDefault,
            placement = if (savedMaximized) WindowPlacement.Maximized else WindowPlacement.Floating
        )

        LaunchedEffect(windowState) {
            snapshotFlow {
                WindowSnapshot(
                    width = windowState.size.width.value,
                    height = windowState.size.height.value,
                    position = windowState.position,
                    placement = windowState.placement
                )
            }
                .distinctUntilChanged()
                .debounce(350.milliseconds)
                .collect { snap ->
                    if (snap.placement == WindowPlacement.Maximized) {
                        settings.putBoolean(WIN_MAX, true)
                    } else {
                        settings.putBoolean(WIN_MAX, false)
                        settings.putFloat(WIN_W, snap.width)
                        settings.putFloat(WIN_H, snap.height)
                        (snap.position as? WindowPosition.Absolute)?.let { pos ->
                            settings.putFloat(WIN_X, pos.x.value)
                            settings.putFloat(WIN_Y, pos.y.value)
                        }
                    }
                }
        }

        val initialSettings = remember {
            SettingsViewModel.loadInitialState().also {
                AppWindowLayer.alwaysOnTop = it.alwaysOnTop
                AppWindowLayer.mode = it.alwaysOnTopMode
            }
        }
        AppWindowLayerEffect()
        var isDarkTheme by remember { mutableStateOf(initialSettings.darkTheme) }
        var themeTopBarColor by remember { mutableStateOf<Color?>(null) }
        var titleBarMode by remember { mutableStateOf(initialSettings.titleBarMode) }

        val appIcon = painterResource(Res.drawable.icon)

        val trayState = rememberTrayState()
        val availableUpdate by AutoUpdater.available.collectAsState()
        val updateLabel = stringResource(Res.string.update_available_title)
        DisposableEffect(trayState) {
            DesktopTrayHolder.trayState = trayState
            onDispose { DesktopTrayHolder.trayState = null }
        }
        Tray(
            state = trayState,
            icon = appIcon,
            tooltip = "Chatone",
            menu = {
                Item("Открыть Chatone") { DesktopMainWindow.bringToFront() }
                availableUpdate?.let { update ->
                    Item("$updateLabel · v${update.version}") {
                        DesktopMainWindow.bringToFront()
                        AutoUpdater.showAvailable()
                    }
                }
                Item("Выход") { requestAppExit() }
            }
        )

        CompositionLocalProvider(LocalWindowExceptionHandlerFactory provides ChatoneWindowExceptionHandlerFactory) {
            Window(
                onCloseRequest = requestAppExit,
                title = "Chatone",
                state = windowState,
                alwaysOnTop = AppWindowLayer.alwaysOnTop,
                undecorated = useCustomTitleBar,
                icon = appIcon,
                onPreviewKeyEvent = { GlobalKeyDispatcher.dispatch(it) }
            ) {
                DisposableEffect(window) {
                    val initialDark = isDarkTheme
                    fun applyChrome() {
                        window.background = NATIVE_WINDOW_BG
                        window.contentPane.background = NATIVE_WINDOW_BG
                        window.applyMinimumSize(height = MIN_CHAT_WINDOW_HEIGHT)
                        loadAppIconImage()?.let {
                            WindowsTitleBar.applyHighQualityIcons(
                                window,
                                it
                            )
                        }
                        if (isWindowsOs && useCustomTitleBar) {
                            WindowsTitleBar.enableWindowsSnapAndTaskbar(window)
                        }
                        runCatching {
                            window.rootPane.putClientProperty(
                                "apple.awt.windowAppearance",
                                "NSAppearanceNameDarkAqua"
                            )
                        }
                        if (!useCustomTitleBar) {
                            val (captionColor, useDark) = resolveTitleBar(
                                initialSettings.titleBarMode, initialDark, null
                            )
                            WindowsTitleBar.applyTitleBarColor(window, captionColor, useDark)
                        }
                    }
                    if (window.isDisplayable) applyChrome()
                    val listener = object : WindowAdapter() {
                        override fun windowOpened(e: WindowEvent) {
                            applyChrome()
                        }
                    }
                    window.addWindowListener(listener)
                    DesktopMainWindow.frame = window
                    onDispose {
                        window.removeWindowListener(listener)
                        if (DesktopMainWindow.frame === window) DesktopMainWindow.frame = null
                    }
                }

                RegisterAppWindow(window, primary = true)

                LaunchedEffect(isDarkTheme, themeTopBarColor, titleBarMode) {
                    TitleBarState.mode = titleBarMode
                    TitleBarState.isDarkTheme = isDarkTheme
                    TitleBarState.themeTopBarColor = themeTopBarColor
                    val (captionColor, useDark) = resolveTitleBar(
                        titleBarMode,
                        isDarkTheme,
                        themeTopBarColor
                    )
                    WindowsTitleBar.applyTitleBarColor(window, captionColor, useDark)
                }

                PopupPortalHost {
                    Box(modifier = Modifier.fillMaxSize()) {
                        App(
                            onAlwaysOnTopChanged = { AppWindowLayer.alwaysOnTop = it },
                            onAlwaysOnTopModeChanged = { AppWindowLayer.mode = it },
                            onThemeChanged = { isDarkTheme = it },
                            onThemeTopBarColorChanged = { themeTopBarColor = it },
                            onTitleBarModeChanged = { titleBarMode = it },
                            windowTitleBar = { currentSettings, onSettingsEvent ->
                                if (useCustomTitleBar) {
                                    val captionColor = TitleBarState.captionColor
                                    ChatoneTitleBar(
                                        title = "Chatone",
                                        icon = appIcon,
                                        background = captionColor,
                                        windowState = windowState,
                                        onMinimize = { window.extendedState = Frame.ICONIFIED },
                                        onToggleMaximize = {
                                            windowState.placement =
                                                if (windowState.placement == WindowPlacement.Maximized)
                                                    WindowPlacement.Floating
                                                else
                                                    WindowPlacement.Maximized
                                        },
                                        onClose = requestAppExit,
                                        trailingContent = {
                                            DesktopTitleBarActions(currentSettings, onSettingsEvent, captionColor)
                                        }
                                    )
                                }
                            }
                        )
                        ChatoneTheme(darkTheme = isDarkTheme) { UpdateAvailableOverlay() }
                    }
                }
            }
        }
    }
}

private data class WindowSnapshot(
    val width: Float,
    val height: Float,
    val position: WindowPosition,
    val placement: WindowPlacement
)

private val appIconImage: BufferedImage? by lazy {
    runCatching {
        val loader = Thread.currentThread().contextClassLoader
            ?: WindowSnapshot::class.java.classLoader
        val stream = loader.getResourceAsStream("icon.png")
            ?: loader.getResourceAsStream(
                "composeResources/chatone.composeapp.generated.resources/drawable/icon.png"
            )
        stream?.use { ImageIO.read(it) }
    }.getOrNull()
}

internal fun loadAppIconImage(): BufferedImage? = appIconImage
