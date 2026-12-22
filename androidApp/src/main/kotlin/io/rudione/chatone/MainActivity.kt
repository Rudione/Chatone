package io.rudione.chatone

import android.Manifest.permission.POST_NOTIFICATIONS
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.rudione.chatone.data.local.DatabaseStartup
import kotlinx.coroutines.flow.combine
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
import io.rudione.chatone.util.system.VideoPresence
import io.rudione.chatone.util.system.savingPower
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

private const val SPLASH_HOLD_MS = 1_500L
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
    private val idleRefreshRate by lazy { IdleRefreshRate(window) }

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
        val app = application as ChatoneApplication
        val splashDeadline = SystemClock.uptimeMillis() + SPLASH_HOLD_MS
        installSplashScreen().setKeepOnScreenCondition {
            app.startup.isOpening && SystemClock.uptimeMillis() < splashDeadline
        }
        super.onCreate(savedInstanceState)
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
        if (app.startup.state.value != DatabaseStartup.State.Ready) showDatabaseProgress()
        if (!leanBack) slowDownToSavePower()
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

    private fun slowDownToSavePower() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(savingPower(), VideoPresence.isOnScreen) { saving, video -> saving && !video }
                    .collect(idleRefreshRate::onSavingChanged)
            }
        }
    }

    private fun showDatabaseProgress() {
        val loading = FrameLayout(this)
        loading.addView(ProgressBar(this), FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        setContentView(loading)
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

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val device = event.device
        return routeKey(
            virtual = device?.isVirtual,
            keyboardType = device?.keyboardType,
            shortcut = { GlobalKeyDispatcher.dispatch(ComposeKeyEvent(event)) },
            fallback = { super.dispatchKeyEvent(event) }
        )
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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!leanBack) idleRefreshRate.onFocusChanged(hasFocus)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if (!leanBack) idleRefreshRate.onInteraction()
    }

    override fun onPause() {
        setAppForeground(false)
        idleRefreshRate.stop()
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
