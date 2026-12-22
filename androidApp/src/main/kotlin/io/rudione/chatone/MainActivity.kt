package io.rudione.chatone

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.Gravity
import android.view.KeyEvent
import android.view.Window
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.ui.input.key.KeyEvent as ComposeKeyEvent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import io.rudione.chatone.data.local.DatabaseStartup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import io.rudione.chatone.data.auth.LoginReturnIntents
import io.rudione.chatone.tv.TvAppScreens
import io.rudione.chatone.util.media.AndroidFilePicker
import io.rudione.chatone.util.platform.currentFormFactor
import io.rudione.chatone.util.system.AndroidNotifier
import io.rudione.chatone.util.system.GlobalKeyDispatcher
import io.rudione.chatone.util.system.NotificationAccess
import io.rudione.chatone.util.system.NotificationLaunches
import io.rudione.chatone.util.system.NotificationTarget
import io.rudione.chatone.util.system.setAppForeground

internal inline fun routeKey(
    virtual: Boolean?,
    keyboardType: Int?,
    shortcut: () -> Boolean,
    fallback: () -> Boolean
): Boolean {
    if (virtual == false && keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC && shortcut()) return true
    return fallback()
}

private const val PENDING_DELIVERY = "chatone.pendingDelivery"

private const val PENDING_CHANNEL = "chatone.pendingChannel"
private const val PENDING_MESSAGE = "chatone.pendingMessage"

internal class PendingLaunch(restored: Boolean?, initial: NotificationTarget?) {
    var pending = restored ?: true
        private set
    var target = initial.takeIf { pending }
        private set

    fun onNewIntent(notification: NotificationTarget?) {
        pending = true
        // A launcher intent can arrive while a database retry dialog is open.
        if (notification != null) target = notification
    }

    fun take(): NotificationTarget? {
        pending = false
        return target.also { target = null }
    }
}

class MainActivity : ComponentActivity() {

    private val leanBack by lazy { currentFormFactor().isLeanBack }
    private var recoveryDialog: AlertDialog? = null
    private var started = false
    private lateinit var pendingLaunch: PendingLaunch

    private val filePickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            AndroidFilePicker.deliver(this, uri)
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            NotificationAccess.onPermissionResult(granted)
        }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Intercept shortcuts through the public Window callback and forward
        // everything else to the Activity, including D-pad and IME events.
        val original = checkNotNull(window.callback)
        window.callback = object : Window.Callback by original {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                val device = event.device
                return routeKey(
                    virtual = device?.isVirtual,
                    keyboardType = device?.keyboardType,
                    shortcut = { GlobalKeyDispatcher.dispatch(ComposeKeyEvent(event)) },
                    fallback = { original.dispatchKeyEvent(event) }
                )
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        AndroidFilePicker.attach { mimeTypes -> filePickerLauncher.launch(mimeTypes) }
        NotificationAccess.attach {
            notificationPermissionLauncher.launch(POST_NOTIFICATIONS)
        }

        val restored = savedInstanceState?.getBoolean(PENDING_DELIVERY, true)
        val target = if (savedInstanceState?.containsKey(PENDING_DELIVERY) == true) {
            NotificationTarget.of(
                savedInstanceState.getString(PENDING_CHANNEL),
                savedInstanceState.getString(PENDING_MESSAGE)
            )
        } else notificationTarget(intent)
        pendingLaunch = PendingLaunch(restored, target)
        val app = application as ChatoneApplication
        if (app.startup.state.value != DatabaseStartup.State.Ready) {
            val loading = FrameLayout(this)
            val wrap = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            loading.addView(ProgressBar(this), FrameLayout.LayoutParams(wrap, wrap, Gravity.CENTER))
            setContentView(loading)
        }
        lifecycleScope.launch {
            app.startup.state.first { state ->
                if (state == DatabaseStartup.State.Failed && !isFinishing) showDatabaseError(app)
                state == DatabaseStartup.State.Ready
            }
            if (isFinishing || isDestroyed) return@launch
            started = true
            if (!leanBack) requestNotificationPermissionIfNeeded()
            if (pendingLaunch.pending) LoginReturnIntents.consume(intent)
            pendingLaunch.take()?.let(NotificationLaunches::publish)
            setContent {
                App(screens = if (leanBack) TvAppScreens else null)
            }
        }
    }

    private fun showDatabaseError(app: ChatoneApplication) {
        recoveryDialog?.dismiss()
        recoveryDialog = AlertDialog.Builder(this)
            .setTitle(R.string.database_error_title)
            .setMessage(R.string.database_error_body)
            .setPositiveButton(R.string.database_retry) { _, _ -> app.openDatabase() }
            .setNegativeButton(R.string.database_exit) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(PENDING_DELIVERY, pendingLaunch.pending)
        pendingLaunch.target?.let { target ->
            outState.putString(PENDING_CHANNEL, target.channelLogin)
            outState.putString(PENDING_MESSAGE, target.messageId)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!started) {
            if (intent.action == Intent.ACTION_VIEW) setIntent(intent)
            pendingLaunch.onNewIntent(notificationTarget(intent))
            return
        }
        setIntent(intent)
        if (!LoginReturnIntents.consume(intent)) notificationTarget(intent)?.let(NotificationLaunches::publish)
    }

    override fun onResume() {
        super.onResume()
        NotificationAccess.refresh()
        setAppForeground(true)
    }

    override fun onPause() {
        setAppForeground(false)
        super.onPause()
    }

    override fun onDestroy() {
        recoveryDialog?.dismiss()
        recoveryDialog = null
        AndroidFilePicker.detach()
        NotificationAccess.detach()
        super.onDestroy()
    }

    private fun notificationTarget(intent: Intent?): NotificationTarget? {
        if (intent?.action != AndroidNotifier.ACTION_OPEN_TARGET) return null
        return NotificationTarget.of(
            intent.getStringExtra(AndroidNotifier.EXTRA_CHANNEL),
            intent.getStringExtra(AndroidNotifier.EXTRA_MESSAGE_ID)
        )
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 33) return
        if (AndroidNotifier.hasPermission(applicationContext)) return
        runCatching {
            notificationPermissionLauncher.launch(POST_NOTIFICATIONS)
        }
    }
}
