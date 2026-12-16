package com.torn.efficient

import android.app.Application
import coil3.SingletonImageLoader
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.notif.NotificationChannels
import com.torn.efficient.core.notif.RefreshScheduler

class TornApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val container = ServiceContainer.init(this)
        SingletonImageLoader.setSafe { container.imageLoader }
        NotificationChannels.ensure(this)
        // Safety-net background refresh (WorkManager, adaptive — no fixed timers).
        // The worker self-gates on "has key", so this is a no-op until sign-in.
        RefreshScheduler.schedulePeriodic(this)
    }
}