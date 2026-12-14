package com.torn.efficient.ui.browser

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.torn.efficient.BuildConfig
import com.torn.efficient.core.data.RefreshScope

/**
 * Open/close state for the single in-app browser, owned by `MainActivity` so
 * any composable can open a target without prop-drilling callbacks.
 *
 * Accumulates the [RefreshScope]s of every target visited in a session and
 * hands them to the caller on close, so a gym + travel trip costs one
 * `getStatus()` and a "peeked and immediately backed out" costs none
 * (plan §4.4/§10).
 */
class BrowserHost(activity: ComponentActivity) {

    private val _isOpen = mutableStateOf(false)

    val isOpen: Boolean get() = _isOpen.value

    var target by mutableStateOf<GameTarget?>(null)
        private set

    val session = BrowserSession(activity)

    private var openedAt = 0L
    private val touched = mutableSetOf<RefreshScope>()

    private val mainHandler = Handler(Looper.getMainLooper())

    /** Closes a sign-in hand-off the player never came back to finish. */
    private val authTeardown = Runnable {
        if (BuildConfig.DEBUG) Log.d(TAG, "auth hand-off abandoned; closing the browser")
        closeBrowser()
        session.destroy()
    }

    /** Opens [target], or navigates the already-open browser. */
    fun open(target: GameTarget) {
        val alreadyOpen = _isOpen.value
        if (!alreadyOpen) {
            openedAt = SystemClock.elapsedRealtime()
            touched.clear()
        }
        this.target = target
        touched += target.refresh
        _isOpen.value = true
        session.load(target, resetHistory = !alreadyOpen)
    }

    /**
     * Closes the browser and reports the scopes that may have changed. The
     * debounced refresh is wired in Phase 2 (`RefreshBus`); this callback is
     * the only exit point.
     */
    fun close(onClosed: (Set<RefreshScope>) -> Unit = {}) {
        if (!_isOpen.value) return
        _isOpen.value = false
        session.scheduleIdleDestroy()
        val elapsed = SystemClock.elapsedRealtime() - openedAt
        val scopes = if (elapsed > MIN_SESSION_MS) touched.toSet() else emptySet()
        touched.clear()
        onClosed(scopes)
    }

    /**
     * The app went to the background. Normally the browser is closed and its
     * WebView destroyed, so returning shows the tab the player left (plan
     * §8.2). A sign-in hand-off is the exception: Google's "tap yes" 2FA
     * prompt opens the Google app, and tearing the browser down there drops
     * the half-finished login. It stays warm for at most [AUTH_GRACE_MS] and
     * is then closed like any other background visit.
     */
    fun onAppStopped() {
        if (session.fileChooserActive) {
            session.onAppStopped()
            return
        }
        if (_isOpen.value && session.isAuthInProgress) {
            session.onAppStopped()
            mainHandler.removeCallbacks(authTeardown)
            mainHandler.postDelayed(authTeardown, AUTH_GRACE_MS)
            return
        }
        closeBrowser()
        session.onAppStopped()
    }

    /** The app is visible again: cancel the abandoned-auth teardown. */
    fun onAppStarted() {
        mainHandler.removeCallbacks(authTeardown)
    }

    private fun closeBrowser() {
        mainHandler.removeCallbacks(authTeardown)
        _isOpen.value = false
        target = null
        touched.clear()
    }

    fun onTrimMemory(level: Int) {
        if (!_isOpen.value) session.onTrimMemory(level)
    }

    private companion object {
        const val TAG = "GameBrowser"

        /** A visit shorter than this is a peek: no API refresh on close. */
        const val MIN_SESSION_MS = 1_500L

        /**
         * How long an interrupted sign-in may stay warm in the background.
         * Matches the browser's five-minute idle kill switch (plan §8.2).
         */
        const val AUTH_GRACE_MS = 5 * 60 * 1000L
    }
}
