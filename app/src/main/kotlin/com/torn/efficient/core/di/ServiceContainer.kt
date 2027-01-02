package com.torn.efficient.core.di

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.cachecontrol.CacheControlCacheStrategy
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.svg.SvgDecoder
import com.torn.efficient.core.api.FfScouterApiV1
import com.torn.efficient.core.api.RateGovernor
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.api.TornApiV2
import com.torn.efficient.core.api.TornHttp
import com.torn.efficient.core.data.ChainAlertStateMachine
import com.torn.efficient.core.data.ChainWatcher
import com.torn.efficient.core.data.LocalDataPurger
import com.torn.efficient.core.data.db.TornDatabase
import com.torn.efficient.core.data.prefs.SettingsRepository
import com.torn.efficient.core.data.repo.AuctionsRepository
import com.torn.efficient.core.data.repo.ChainRepository
import com.torn.efficient.core.data.repo.EventsRepository
import com.torn.efficient.core.data.repo.FactionWarRepository
import com.torn.efficient.core.data.repo.FfScouterRepository
import com.torn.efficient.core.data.repo.ForumRepository
import com.torn.efficient.core.data.repo.StatusRepository
import com.torn.efficient.core.data.repo.StockRepository
import com.torn.efficient.core.data.RefreshBus
import com.torn.efficient.core.notif.ChainAlarmReceiver
import com.torn.efficient.core.notif.ChainAlertNotifier
import com.torn.efficient.core.notif.ChainWatchService
import com.torn.efficient.core.notif.NotificationScheduler
import com.torn.efficient.core.notif.RefreshScheduler
import com.torn.efficient.core.notif.StockAlertNotifier
import com.torn.efficient.core.timer.TimerService
import io.ktor.client.HttpClient
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

/**
 * Manual dependency injection (no DI framework in v0 — keeps the dependency list short).
 * One instance per process, created by [com.torn.efficient.TornApp] and reachable
 * from ViewModels and the WorkManager worker via [get].
 */
class ServiceContainer(context: Context) {

    private val appContext: Context = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val database: TornDatabase = TornDatabase.build(appContext)

    private val governor: RateGovernor = RateGovernor(
        callsPerMinute = RateGovernor.DEFAULT_CALLS_PER_MINUTE,
        scope = appScope,
    ).also { it.start() }

    /** SEC-07: one hardened client shared by status and forum traffic. */
    private val httpClient: HttpClient = TornHttp.client()

    /**
     * Avatar and stock-logo image pipeline. Separate OkHttp stack from
     * [httpClient]: the Ktor client injects the API key into `api.torn.com`
     * URLs, while this one only ever sees public image URLs handed over by the
     * API (`profileimages.torn.com`, `www.torn.com` stock logos).
     *
     * The CDN serves content-addressed pictures with
     * `Cache-Control: public, max-age=2678400, immutable`, so the cache-control
     * strategy keeps them for the header lifetime; Coil sizes each request from
     * the modifier and downsamples at decode time. The explicit timeouts keep a
     * stalled logo/avatar request bounded.
     */
    private val imageHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TornHttp.CONNECT_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
            .readTimeout(TornHttp.SOCKET_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
            .writeTimeout(TornHttp.SOCKET_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
            .callTimeout(TornHttp.REQUEST_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
            .build()
    }

    @OptIn(ExperimentalCoilApi::class)
    val imageLoader: ImageLoader by lazy {
        ImageLoader.Builder(appContext)
            .components {
                // Torn stock logos are SVG; the same Coil pipeline decodes
                // them alongside the existing avatar fetcher.
                add(SvgDecoder.Factory())
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { imageHttpClient },
                        cacheStrategy = { CacheControlCacheStrategy() },
                    ),
                )
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(appContext, 0.10)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(appContext.cacheDir.resolve("avatar_cache"))
                    .maxSizeBytes(50L * 1024 * 1024)
                    .build()
            }
            .build()
    }

    private val api: TornApi = TornApiV2(
        keyProvider = { settings.apiKey() },
        governor = governor,
        scope = appScope,
        client = httpClient,
    )

    private val settings: SettingsRepository = SettingsRepository(appContext, api)

    private val statusRepository = StatusRepository(api, database.statusDao())
    private val factionWarRepository = FactionWarRepository(api, statusRepository)
    private val eventsRepository = EventsRepository(api, database.eventDao())
    private val chainRepository = ChainRepository(database.chainDao())
    private val stockRepository = StockRepository(
        api = api,
        dao = database.stockDao(),
        alertSink = { events -> StockAlertNotifier.post(appContext, events) },
    )
    private val forumRepository = ForumRepository.create(
        keyProvider = { settings.apiKey() },
        defaultClient = { httpClient },
        governor = governor,
    )
    private val auctionsRepository = AuctionsRepository.create(
        keyProvider = { settings.apiKey() },
        defaultClient = { httpClient },
        governor = governor,
    )

    /**
     * FFScouter estimates: opt-in third-party data, batched and cached in memory
     * for [FfScouterRepository.DEFAULT_TTL_MS]. Nothing is persisted; the
     * repository returns empty until the feature is enabled *and* an FFScouter
     * key is stored (two-key model, ADR-009 — never the Torn key).
     */
    private val ffScouterRepository = FfScouterRepository(
        api = FfScouterApiV1(
            keyProvider = { settings.ffScouterKey },
            client = httpClient,
        ),
        enabled = { settings.ffScouterEnabled && !settings.ffScouterKey.isNullOrBlank() },
    )

    private val notificationScheduler = NotificationScheduler(appContext)

    private val timerService = TimerService(appContext)

    val chainWatcher: ChainWatcher = ChainWatcher(
        repository = chainRepository,
        api = api,
        scope = appScope,
        clock = { SystemClock.elapsedRealtime() },
        alertSink = ChainWatcher.AlertSink { factionId, decision ->
            ChainAlertNotifier.postAlerts(appContext, factionId, decision)
        },
        // Persist the alert machine across restarts: the fired mask stops
        // thresholds re-notifying mid-chain; the last chain id lets the
        // machine tell "same chain still running" from "new chain".
        loadMemory = {
            val lastChainId = settings.chainWatchLastChainId
            ChainAlertStateMachine.Memory(
                lastReading = if (lastChainId != 0L) {
                    ChainAlertStateMachine.Reading(chainId = lastChainId)
                } else null,
                firedMask = settings.chainAlertFiredMask,
            )
        },
        saveMemory = { memory ->
            settings.chainAlertFiredMask = memory.firedMask
            settings.chainWatchLastChainId = memory.lastReading?.chainId ?: 0L
        },
        // Exact-alarm wake for the next threshold confirm poll (plan §5.6),
        // so alerts fire on time in Doze. Degrades to the watcher's
        // in-process wake when exact alarms are unavailable/revoked.
        alarmScheduler = { triggerAtElapsed ->
            val alarms = appContext.getSystemService(AlarmManager::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                ChainAlarmReceiver.REQUEST_CODE,
                Intent(appContext, ChainAlarmReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            when {
                triggerAtElapsed == null -> alarms.cancel(pendingIntent)
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || alarms.canScheduleExactAlarms() -> {
                    val wallMs = System.currentTimeMillis() +
                        (triggerAtElapsed - SystemClock.elapsedRealtime())
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wallMs, pendingIntent)
                }
                else -> Log.w(
                    "ServiceContainer",
                    "Exact alarms unavailable — chain threshold alerts rely on the in-process wake",
                )
            }
        },
    )

    val refreshBus = RefreshBus()

    /** SEC-11: "Remove key" also wipes every local trace of the player. */
    private val localDataPurger = LocalDataPurger(
        clearStatus = { database.statusDao().clear() },
        clearEvents = {
            database.eventDao().clear()
            eventsRepository.clearUnseenCount()
        },
        clearChain = {
            database.chainDao().clearAll()
            database.chainDao().clearState()
        },
        clearStocks = { database.stockDao().clearAll() },
        clearFfScouter = { ffScouterRepository.clear() },
        cancelRefresh = { RefreshScheduler.cancel(appContext) },
        clearNotifications = { notificationScheduler.clearState() },
        cancelTimers = { timerService.cancelAll() },
        stopChainWatch = { ChainWatchService.stop(appContext) },
        clearAvatars = {
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        },
    )

    // Public accessors ------------------------------------------------------

    fun statusRepository(): StatusRepository = statusRepository
    fun factionWarRepository(): FactionWarRepository = factionWarRepository
    fun eventsRepository(): EventsRepository = eventsRepository
    fun forumRepository(): ForumRepository = forumRepository
    fun auctionsRepository(): AuctionsRepository = auctionsRepository
    fun chainRepository(): ChainRepository = chainRepository
    fun stockRepository(): StockRepository = stockRepository
    fun api(): TornApi = api
    fun ffScouterRepository(): FfScouterRepository = ffScouterRepository
    fun settingsRepository(): SettingsRepository = settings
    fun notificationScheduler(): NotificationScheduler = notificationScheduler
    fun timerService(): TimerService = timerService
    fun localDataPurger(): LocalDataPurger = localDataPurger
    fun scope(): CoroutineScope = appScope
    fun appContext(): Context = appContext

    companion object {
        @Volatile
        private var instance: ServiceContainer? = null

        fun init(context: Context): ServiceContainer =
            instance ?: synchronized(this) {
                instance ?: ServiceContainer(context).also { instance = it }
            }

        fun get(): ServiceContainer = instance
            ?: error("ServiceContainer not initialised — call init() in Application.onCreate()")
    }
}

/** Convenience for services/workers that only have an application context. */
fun Context.container(): ServiceContainer = ServiceContainer.get()