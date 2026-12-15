package com.torn.efficient.core.notif

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import com.torn.efficient.R
import com.torn.efficient.core.data.ChainWatcher
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.ui.browser.GameTarget
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Foreground service that hosts the chain watcher loop (plan §5.6).
 *
 * - Type `dataSync`, `START_STICKY`, restored from the persisted watch faction
 *   when the system restarts it.
 * - The ongoing notification carries a Stop action; `onTimeout()` stops the
 *   service when the OS kills the foreground slot.
 * - All heavy lifting lives in [ChainWatcher]; this class is thin Android glue.
 */
class ChainWatchService : Service() {

    companion object {
        const val ACTION_START = "com.torn.efficient.action.CHAIN_WATCH_START"
        const val ACTION_STOP = "com.torn.efficient.action.CHAIN_WATCH_STOP"
        const val EXTRA_FACTION_ID = "faction_id"
        const val EXTRA_INTERVAL_MS = "interval_ms"
        private const val ONGOING_ID = 4100
        private const val TAG = "ChainWatchService"

        /** Start (or restart) the watcher via the foreground service. */
        fun start(context: Context, factionId: Long, intervalMs: Long) {
            val intent = Intent(context, ChainWatchService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_FACTION_ID, factionId)
                putExtra(EXTRA_INTERVAL_MS, intervalMs)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        /** Ask the service to stop watching. */
        fun stop(context: Context) {
            val intent = Intent(context, ChainWatchService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopWatching()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> startFromIntent(intent)
        }
        return START_STICKY
    }

    override fun onTimeout(stopResult: Int) {
        Log.w(TAG, "onTimeout($stopResult) — stopping watcher")
        stopWatching()
        stopSelfResult(stopResult)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startFromIntent(intent: Intent?) {
        val factionId = intent?.getLongExtra(EXTRA_FACTION_ID, 0L) ?: 0L
        val intervalMs = intent?.getLongExtra(EXTRA_INTERVAL_MS,
            ChainWatcher.DEFAULT_INTERVAL_MS) ?: ChainWatcher.DEFAULT_INTERVAL_MS
        if (factionId <= 0L) {
            Log.w(TAG, "Start without faction id — ignoring")
            stopSelf()
            return
        }
        startForegroundInternal(factionId)
        val container = ServiceContainer.get()
        container.chainWatcher.start(factionId, intervalMs)
    }

    private fun stopWatching() {
        val container = ServiceContainer.get()
        container.chainWatcher.stop()
        val manager = getSystemService(NotificationManager::class.java)
        manager.cancel(ONGOING_ID)
    }

    private fun startForegroundInternal(factionId: Long) {
        val stopIntent = PendingIntent.getService(
            this,
            ONGOING_ID + 1,
            Intent(this, ChainWatchService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val openIntent = PendingIntent.getActivity(
            this,
            ONGOING_ID,
            Intent(this, com.torn.efficient.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(com.torn.efficient.ui.browser.GAME_TARGET_EXTRA, GameTarget.FactionChain.key)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification: Notification = NotificationCompat.Builder(this, NotificationChannels.CHAIN_WATCH)
            .setSmallIcon(R.drawable.ic_stat_torn)
            .setContentTitle("Watching faction chain")
            .setContentText("Faction $factionId — tap to open the Chain tab")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Stop", stopIntent)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ONGOING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(ONGOING_ID, notification)
        }
    }
}
