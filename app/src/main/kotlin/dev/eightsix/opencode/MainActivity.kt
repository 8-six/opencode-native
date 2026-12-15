package dev.eightsix.opencode

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.data.notify.NotificationWatcher
import dev.eightsix.opencode.core.data.notify.Notifier
import dev.eightsix.opencode.core.data.pairing.PairingLinkParser
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AppPrefs
import dev.eightsix.opencode.core.model.BackgroundSync
import dev.eightsix.opencode.core.model.MotionPreference
import dev.eightsix.opencode.core.model.ServersState
import dev.eightsix.opencode.core.model.ThemeMode
import dev.eightsix.opencode.feature.settings.UpdatePrompt
import dev.eightsix.opencode.ui.AppLockScreen
import dev.eightsix.opencode.ui.DeepLink
import dev.eightsix.opencode.ui.DeviceAuth
import dev.eightsix.opencode.ui.OpenCodeApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var prefsStore: AppPrefsStore

    @Inject lateinit var connections: ConnectionManager

    @Inject lateinit var watcher: NotificationWatcher

    @Inject lateinit var serverStore: dev.eightsix.opencode.core.datastore.ServerStore

    private val deepLink = mutableStateOf<DeepLink?>(null)
    private val pairLink = mutableStateOf<String?>(null)
    private val locked = mutableStateOf(false)
    private val authError = mutableStateOf<String?>(null)
    private val deviceAuth by lazy { DeviceAuth(this) }
    private var appLockEnabled = false
    private var lockPrefSeen = false
    private var authLaunched = false

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Hilt injects `watcher` in super.onCreate(), so it can only be used from here on.
        watcher.start()
        // Ask for notifications only once there is a server to notify about, not on the first screen.
        val asked = getSharedPreferences("permissions", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !asked.getBoolean(KEY_ASKED_NOTIFICATIONS, false)) {
            lifecycleScope.launch {
                serverStore.state.first { it.profiles.isNotEmpty() }
                asked.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, true).apply()
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        deepLink.value = parseDeepLink(intent)
        pairLink.value = parsePairLink(intent)
        setContent {
            val loaded by prefsStore.prefs.collectAsState(initial = null)
            val prefs = loaded ?: AppPrefs()
            val servers by serverStore.state.collectAsState(initial = ServersState())
            val connectionMap by connections.connections.collectAsState()
            val activeId = servers.activeServerId
            val sessionCount by
                produceState(0, activeId, connectionMap) {
                    val live = activeId?.let { connectionMap[it]?.live }
                    if (live == null) {
                        value = 0
                    } else {
                        live.sessions.collect { sessions -> value = activeSessionCount(sessions) }
                    }
                }
            val dark =
                when (prefs.themeMode) {
                    ThemeMode.System -> isSystemInDarkTheme()
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                }
            androidx.compose.runtime.LaunchedEffect(prefs.hideInRecents) {
                (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager)
                    .appTasks
                    .firstOrNull()
                    ?.setExcludeFromRecents(prefs.hideInRecents)
            }
            DisposableEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose {}
            }
            LaunchedEffect(loaded != null, prefs.appLock) {
                if (loaded == null) return@LaunchedEffect
                appLockEnabled = prefs.appLock
                if (!prefs.appLock) {
                    locked.value = false
                    authError.value = null
                } else if (!lockPrefSeen) {
                    locked.value = true
                }
                lockPrefSeen = true
            }
            LaunchedEffect(locked.value) {
                if (locked.value && !authLaunched) requestUnlock()
            }
            OpenCodeTheme(prefs) {
                val background = MaterialTheme.colorScheme.background
                val reduceMotion = LocalReduceMotion.current
                SideEffect { window.setBackgroundDrawable(ColorDrawable(background.toArgb())) }
                SideEffect(prefs.appLock) {
                    if (prefs.appLock) {
                        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
                Surface(Modifier.fillMaxSize(), color = background) {
                    if (loaded != null) {
                        if (locked.value) {
                            AppLockScreen(error = authError.value, onUnlock = ::requestUnlock)
                        } else {
                            OpenCodeApp(
                                versionName = version,
                                showOnboarding = !prefs.onboardingDone,
                                onFinishOnboarding = { lifecycleScope.launch { prefsStore.update { it.copy(onboardingDone = true) } } },
                                deepLink = deepLink.value,
                                onConsumeDeepLink = { deepLink.value = null },
                                pairLink = pairLink.value,
                                onConsumePairLink = { pairLink.value = null },
                                reduceMotion = reduceMotion,
                                serverCount = servers.profiles.size,
                                activeServerId = activeId,
                                sessionCount = sessionCount,
                            )
                            UpdatePrompt(autoCheck = prefs.autoUpdateCheck)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink.value = parseDeepLink(intent)
        pairLink.value = parsePairLink(intent)
    }

    /** A pairing link opened from outside (an `opencode-native://pair` link) or shared as text. */
    private fun parsePairLink(intent: Intent?): String? {
        val text =
            when (intent?.action) {
                Intent.ACTION_VIEW -> intent.dataString
                Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
                else -> null
            }
        return text?.takeIf { PairingLinkParser.parse(it) != null }
    }

    private fun parseDeepLink(intent: Intent?): DeepLink? {
        val server = intent?.getStringExtra(Notifier.EXTRA_SERVER) ?: return null
        val session = intent.getStringExtra(Notifier.EXTRA_SESSION) ?: return null
        return DeepLink(server, session)
    }

    /** Shows the platform device-credential prompt; cancelling keeps the lock screen visible. */
    private fun requestUnlock() {
        if (!deviceAuth.isAvailable()) {
            authError.value = getString(R.string.lock_no_credential)
            return
        }
        authLaunched = true
        authError.value = null
        deviceAuth.request(
            onSuccess = {
                locked.value = false
                authLaunched = false
                authError.value = null
            },
            onError = { message ->
                authLaunched = false
                authError.value = message?.takeIf { it.isNotBlank() } ?: getString(R.string.lock_cancelled)
            },
        )
    }

    override fun onStart() {
        super.onStart()
        // A running SyncService sees this and stops itself; stopService() here could race a pending start and crash.
        connections.setForeground(true)
    }

    override fun onStop() {
        if (appLockEnabled) locked.value = true
        connections.setForeground(false)
        // A rotation or other configuration change stops and starts the activity at once; no background sync then.
        if (isChangingConfigurations) {
            super.onStop()
            return
        }
        lifecycleScope.launch {
            val mode = prefsStore.prefs.first().backgroundSync
            val wanted = mode == BackgroundSync.Always || (mode == BackgroundSync.WhileRunning && connections.anyBusy())
            if (wanted && !connections.isForeground) {
                runCatching {
                    ContextCompat.startForegroundService(this@MainActivity, Intent(this@MainActivity, SyncService::class.java))
                }
            }
        }
        super.onStop()
    }
}

internal fun activeSessionCount(sessions: Map<String, dev.eightsix.opencode.core.model.SessionInfo>): Int =
    sessions.values.count { it.parentID == null && it.time.archived == null }

private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"
