package com.torn.efficient.core.notif

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.torn.efficient.core.di.ServiceContainer
import kotlinx.coroutines.launch

/**
 * Exact-alarm wake for the chain watcher's next threshold (plan §5.6):
 * runs one confirm poll so the alert fires on time even while the device
 * dozes. Armed/cancelled by the scheduler wired in [ServiceContainer];
 * firing while not watching is a no-op (`confirmPoll` guards on stopped).
 */
class ChainAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        Log.i(TAG, "Chain threshold alarm fired — running confirm poll")
        val pendingResult = goAsync()
        val container = ServiceContainer.get()
        container.scope().launch {
            try {
                container.chainWatcher.confirmPoll()
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val REQUEST_CODE = 4102
        private const val TAG = "ChainAlarmReceiver"
    }
}
