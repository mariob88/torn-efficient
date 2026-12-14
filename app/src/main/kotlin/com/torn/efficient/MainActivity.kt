package com.torn.efficient

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.ui.AppRoot
import com.torn.efficient.ui.browser.BrowserHost
import com.torn.efficient.ui.browser.GAME_TARGET_EXTRA
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.theme.TornEfficientTheme

class MainActivity : ComponentActivity() {

    private lateinit var host: BrowserHost

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Result ignored: NotificationScheduler gates on the permission itself.
        }

    /** Receives the file chosen inside the in-app browser (forum/market uploads). */
    private val filePicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            host.session.onFileChooserResult(result.resultCode, result.data)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = ServiceContainer.init(this)

        host = BrowserHost(this)
        host.session.setFileChooserHandler { intent -> filePicker.launch(intent) }

        setContent {
            TornEfficientTheme {
                AppRoot(container = container, host = host)
            }
        }

        // Notification taps carry a target key (plan §11); unknown keys are ignored.
        handleIntent(intent)

        // Ask for the notification permission once on Android 13+ (best effort).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /**
     * Backgrounded: the browser is closed and its WebView destroyed, except
     * while a sign-in hand-off is in progress (plan §8.2).
     */
    override fun onStop() {
        super.onStop()
        host.onAppStopped()
    }

    /** Back in the foreground: cancel an abandoned sign-in teardown. */
    override fun onStart() {
        super.onStart()
        host.onAppStarted()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        host.onTrimMemory(level)
    }

    override fun onDestroy() {
        super.onDestroy()
        host.session.destroy()
    }

    private fun handleIntent(intent: Intent?) {
        val target = GameTarget.fromKey(intent?.getStringExtra(GAME_TARGET_EXTRA)) ?: return
        host.open(target)
    }
}
