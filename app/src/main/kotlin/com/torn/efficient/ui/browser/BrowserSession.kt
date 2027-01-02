package com.torn.efficient.ui.browser

import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import com.torn.efficient.BuildConfig

/** Why the current page could not be shown (plan §13). */
sealed interface BrowserError {
    /** No usable network connection. */
    data object Offline : BrowserError

    /** Torn (or its CDN) answered with a 5xx status. */
    data class Http(val code: Int) : BrowserError

    /** Anything else (unsupported scheme, renderer issue, …). */
    data class Other(val description: String?) : BrowserError
}

/**
 * Owns exactly one [WebView] and the browser UI state. Nothing else in the
 * app touches a `WebView`.
 *
 * Lifecycle (plan §4.5): created on the first tap, kept warm while the app is
 * in the foreground (and across a sign-in hand-off, see [isAuthInProgress]),
 * destroyed on `Activity.onStop`, after five minutes without use, on memory
 * pressure, or when the renderer dies. It is never used to read the page — all
 * game data still comes from the API.
 */
class BrowserSession(private val context: Context) {

    // Compose-observable UI state ------------------------------------------

    var progress by mutableFloatStateOf(0f)
        private set
    var title by mutableStateOf("")
        private set
    var canGoBack by mutableStateOf(false)
        private set
    var canGoForward by mutableStateOf(false)
        private set
    var error by mutableStateOf<BrowserError?>(null)
        private set
    var loading by mutableStateOf(false)
        private set

    /** True while the system file picker is on top (see [onAppStopped]). */
    var fileChooserActive: Boolean = false
        private set

    /**
     * True while a sign-in hand-off is in progress: the OAuth popup is open
     * or the visible page is a provider/login page. Following Google's "tap
     * yes" 2FA prompt opens the Google app and stops this activity; destroying
     * the WebView then would drop the half-finished login (see [onAppStopped]).
     */
    val isAuthInProgress: Boolean
        get() = popupView != null ||
            AuthFlow.isAuthUrl(webView?.url) ||
            AuthFlow.isAuthUrl(lastUrl)

    private var webView: WebView? = null
    private var parent: ViewGroup? = null
    private var lastUrl: String? = null
    private var clearHistoryOnFinish = false

    /**
     * A 5xx response recorded by `onReceivedHttpError`, waiting for the
     * page-finish decision ([shouldShowHttpCard]). The card is no longer
     * shown on the response alone: Torn answers some requests (notably
     * profile pages) with a 503 status but the full real page as the body,
     * and touch/scroll-triggered background fetches can arrive classified
     * as main-frame without being a navigation at all.
     */
    private data class PendingHttpError(val code: Int, val url: String?)

    private var pendingHttpError: PendingHttpError? = null

    private var fileChooserHandler: ((Intent) -> Unit)? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    /** Cached source of the city-map overlay script (see [injectMapOverlay]). */
    private var mapOverlayScript: String? = null

    /** The OAuth popup (`window.open`), shown in its own dialog. */
    private var popupView: WebView? = null
    private var popupDialog: Dialog? = null
    private var popupEndedOnTorn = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private val idleDestroy = Runnable { if (parent == null) destroy() }

    // ---------------------------------------------------------------------
    // Public API
    // ---------------------------------------------------------------------

    /** Registers the activity-result launcher used by `onShowFileChooser`. */
    fun setFileChooserHandler(handler: (Intent) -> Unit) {
        fileChooserHandler = handler
    }

    /** Creates the WebView without navigating (optional warm-up, plan §8.4). */
    fun warm() {
        ensureWebView()
    }

    /**
     * Loads [target]. [resetHistory] is used when the browser is opened from
     * behind a closed overlay so that "back" leaves the browser instead of
     * walking through pages from a previous visit.
     */
    fun load(target: GameTarget, resetHistory: Boolean = false) {
        val url = TornUrls.of(target)
        val view = ensureWebView()
        cancelIdleDestroy()
        if (resetHistory) view.clearHistory()
        lastUrl = url
        title = ""
        error = null
        pendingHttpError = null
        loading = true
        progress = 0f
        // A fresh open must not remember Torn's redirect hop (e.g.
        // halloffame.php -> page.php?sid=hof), otherwise the first back tap
        // lands on the redirect source and immediately bounces again.
        clearHistoryOnFinish = resetHistory
        view.loadUrl(url)
    }

    /**
     * Re-parents the warm WebView into the Compose `AndroidView` container.
     * A WebView can only have one parent, so detach it first (plan §6.4).
     */
    fun attachTo(container: ViewGroup) {
        parent = container
        cancelIdleDestroy()
        val view = ensureWebView()
        val current = view.parent as? ViewGroup
        if (current !== container) current?.removeView(view)
        if (view.parent == null) {
            container.addView(
                view,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }
    }

    /** Called when the browser overlay leaves the composition. */
    fun onDetached() {
        parent = null
        if (webView != null) scheduleIdleDestroy()
    }

    fun reload() {
        val view = ensureWebView()
        val url = view.url ?: lastUrl ?: return
        error = null
        pendingHttpError = null
        loading = true
        view.loadUrl(url)
    }

    fun goBack() {
        val view = webView ?: return
        if (view.canGoBack()) view.goBack()
    }

    fun goForward() {
        val view = webView ?: return
        if (view.canGoForward()) view.goForward()
    }

    fun stop() {
        webView?.stopLoading()
        pendingHttpError = null
        loading = false
    }

    /** "Log out of Torn": drop the WebView session, then show the home page. */
    fun clearTornCookies() {
        val cookies = CookieManager.getInstance()
        cookies.removeAllCookies {
            cookies.flush()
            webView?.let { view ->
                lastUrl = TornUrls.HOME
                title = ""
                error = null
                pendingHttpError = null
                loading = true
                progress = 0f
                view.clearHistory()
                view.loadUrl(TornUrls.HOME)
            }
        }
    }

    /**
     * Flushes the Torn login to disk and frees the WebView. Kept alive while
     * the system file picker is on top or a sign-in hand-off is in progress
     * (e.g. the Google 2FA "tap yes" prompt): both stop the activity but must
     * not lose the page the flow lives in. The caller bounds how long an auth
     * hand-off may stay warm.
     */
    fun onAppStopped() {
        CookieManager.getInstance().flush()
        if (fileChooserActive || isAuthInProgress) {
            if (BuildConfig.DEBUG) Log.d(TAG, "app stopped: keeping the WebView")
            return
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "app stopped: destroying the WebView")
        destroy()
    }

    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && parent == null) destroy()
    }

    /** Idle kill switch: five minutes without the browser open (plan §8.2). */
    fun scheduleIdleDestroy() {
        mainHandler.removeCallbacks(idleDestroy)
        mainHandler.postDelayed(idleDestroy, IDLE_DESTROY_MS)
    }

    fun destroy() {
        cancelIdleDestroy()
        closePopup(reloadMain = false)
        if (webView != null && BuildConfig.DEBUG) Log.d(TAG, "destroy webview")
        releaseWebView()
        parent = null
        lastUrl = null
        clearHistoryOnFinish = false
        loading = false
        progress = 0f
        canGoBack = false
        canGoForward = false
        error = null
        pendingHttpError = null
        title = ""
    }

    // ---------------------------------------------------------------------
    // Activity-result plumbing (file uploads)
    // ---------------------------------------------------------------------

    fun onFileChooserResult(resultCode: Int, data: Intent?) {
        val callback = filePathCallback ?: return
        filePathCallback = null
        fileChooserActive = false
        callback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
    }

    internal fun onShowFileChooser(
        callback: ValueCallback<Array<Uri>>?,
        params: WebChromeClient.FileChooserParams?,
    ): Boolean {
        val handler = fileChooserHandler
        if (callback == null || handler == null) return false
        val intent = params?.createIntent() ?: return false
        filePathCallback = callback
        fileChooserActive = true
        return try {
            handler(intent)
            true
        } catch (_: ActivityNotFoundException) {
            if (BuildConfig.DEBUG) Log.d(TAG, "No activity can handle the file chooser")
            filePathCallback = null
            fileChooserActive = false
            callback.onReceiveValue(null)
            false
        }
    }

    // ---------------------------------------------------------------------
    // OAuth popups (`window.open`)
    // ---------------------------------------------------------------------

    /**
     * Torn's "Sign in with Google / Apple" buttons open a popup with
     * `window.open`. Blocking the popup makes the tap do nothing at all, so
     * the login can never complete. The popup is a second WebView in a
     * full-screen dialog; it shares the cookie jar with the main view, so the
     * session it creates is the one the game pages use.
     */
    internal fun onCreateWindow(resultMsg: Message?): Boolean {
        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
        val activity = context as? Activity ?: return false
        if (popupView != null) return false // one login popup at a time

        val view = WebView(context)
        configurePopup(view)
        popupEndedOnTorn = false

        view.webViewClient = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PopupWebViewClient26(this)
        } else {
            PopupWebViewClient(this)
        }
        view.webChromeClient = PopupChromeClient(this)

        transport.webView = view
        resultMsg.sendToTarget()
        showPopup(activity, view)
        return true
    }

    internal fun trackPopupNavigation(url: String?) {
        if (url == null || url == "about:blank") return
        if (BuildConfig.DEBUG) Log.d(TAG, "popup: $url")
        popupEndedOnTorn = TornUrls.isInternal(url)
    }

    private fun showPopup(activity: Activity, view: WebView) {
        val dialog = Dialog(activity)
        dialog.setContentView(view)
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnDismissListener {
            if (popupView === view) closePopup(reloadMain = popupEndedOnTorn)
        }
        popupView = view
        popupDialog = dialog
        dialog.show()
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
    }

    /**
     * Tears the popup down. If its last page was Torn (the OAuth callback
     * landed back in the app), reload the main page so the new session is
     * picked up. A provider popup that posts the token to `window.opener` is
     * left alone: Torn's own script is still completing the login, and a
     * reload here would cancel it.
     */
    internal fun closePopup(reloadMain: Boolean) {
        val view = popupView ?: return
        val dialog = popupDialog
        popupView = null
        popupDialog = null
        dialog?.setOnDismissListener(null)
        if (dialog?.isShowing == true) dialog.dismiss()
        (view.parent as? ViewGroup)?.removeView(view)
        view.stopLoading()
        view.destroy()
        if (reloadMain && webView != null) reload()
    }

    /** The OAuth page called `window.close()`. */
    internal fun onPopupClosedByPage() {
        if (BuildConfig.DEBUG) Log.d(TAG, "popup closed by the page")
        closePopup(reloadMain = popupEndedOnTorn)
    }

    // ---------------------------------------------------------------------
    // WebView callbacks (called from the clients below)
    // ---------------------------------------------------------------------

    internal fun openExternal(uri: Uri) {
        // Waydroid has no browser: the helper ignores that rather than crash (plan §13).
        openExternalUrl(context, uri.toString())
    }

    /** Hands the page currently on screen to the system browser (error-card escape hatch). */
    fun openInBrowser() {
        val url = webView?.url ?: lastUrl ?: return
        openExternal(url.toUri())
    }

    internal fun onPageStarted(url: String?) {
        loading = true
        error = null
        title = ""
        // A 5xx recorded for a different URL belonged to some other load
        // (frame/fragment/background fetch): drop it. The same URL keeps
        // its pending error — a soft-503 document response arrives before
        // pageStarted, and the finish decision has the final word.
        if (pendingHttpError != null && pendingHttpError?.url != url) {
            pendingHttpError = null
        }
    }

    internal fun onPageFinished(url: String?) {
        if (url != null) lastUrl = url
        loading = false
        // Deferred 5xx decision: only now, with the finished page in hand,
        // do we know whether the error response was the document and
        // whether anything actually rendered.
        val pending = pendingHttpError
        pendingHttpError = null
        if (pending != null && shouldShowHttpCard(pending.url, url, title)) {
            error = BrowserError.Http(pending.code)
        }
        if (error == null) progress = 1f
        if (clearHistoryOnFinish) {
            // Drop the initial redirect hop so "Back" starts at the page the
            // player actually sees (halloffame.php -> page.php?sid=hof, …).
            clearHistoryOnFinish = false
            webView?.clearHistory()
        }
        syncHistory()
        if (BuildConfig.DEBUG) Log.d(TAG, "finished $url (title=$title)")
        // The city-map item overlay (issue #108) is injected only on Torn's
        // city page; every other page is left untouched.
        if (TornUrls.isCityMap(url)) injectMapOverlay()
    }

    /**
     * Injects the highlight-only city-map overlay ([assets]/map_overlay.js)
     * into the finished page. Fail-safe: a missing or unreadable asset, or a
     * dead renderer, logs at debug level and does nothing else — the overlay
     * must never break browsing. The page itself stays read-only: the script
     * only reads data Torn's own page loaded and draws markers; it never
     * requests anything and never picks items up.
     */
    private fun injectMapOverlay() {
        val view = webView ?: return
        try {
            val script = mapOverlayScript
                ?: context.assets.open(MAP_OVERLAY_ASSET)
                    .bufferedReader()
                    .use { it.readText() }
                    .also { mapOverlayScript = it }
            view.evaluateJavascript(script, null)
            if (BuildConfig.DEBUG) Log.d(TAG, "map overlay injected")
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.d(TAG, "map overlay skipped: ${e.message}")
        }
    }

    internal fun onTitleChanged(value: String?) {
        if (!value.isNullOrBlank()) {
            title = value
            if (BuildConfig.DEBUG) Log.d(TAG, "title=$value")
        }
    }

    internal fun onProgressChanged(newProgress: Int) {
        progress = newProgress.coerceIn(0, 100) / 100f
    }

    internal fun onMainFrameError(webError: WebResourceError?) {
        val code = webError?.errorCode ?: 0
        error = when (code) {
            WebViewClient.ERROR_HOST_LOOKUP,
            WebViewClient.ERROR_CONNECT,
            WebViewClient.ERROR_TIMEOUT,
            WebViewClient.ERROR_IO,
            -> BrowserError.Offline
            else -> BrowserError.Other(webError?.description?.toString())
        }
        // The load died instead of finishing: a recorded 5xx no longer
        // needs its finish decision, this error already covers the user.
        pendingHttpError = null
        loading = false
    }

    internal fun onHttpError(url: String?, response: WebResourceResponse?) {
        val code = response?.statusCode ?: return
        // 4xx is Torn's own error page; only server failures are recorded.
        // No card yet: onPageFinished decides (see shouldShowHttpCard).
        if (code >= 500) {
            pendingHttpError = PendingHttpError(code, url)
        }
    }

    internal fun syncHistory() {
        webView?.let {
            canGoBack = it.canGoBack()
            canGoForward = it.canGoForward()
        }
    }

    /** `onRenderProcessGone`: recreate the WebView and reload the last page. */
    internal fun recoverAfterRendererGone() {
        Log.w(TAG, "WebView renderer gone; recreating")
        val url = lastUrl
        val holder = parent
        releaseWebView()
        if (holder != null) attachTo(holder)
        if (url != null) {
            loading = true
            error = null
            pendingHttpError = null
            ensureWebView().loadUrl(url)
        }
    }

    // ---------------------------------------------------------------------
    // Internals
    // ---------------------------------------------------------------------

    private fun cancelIdleDestroy() {
        mainHandler.removeCallbacks(idleDestroy)
    }

    private fun releaseWebView() {
        val view = webView ?: return
        webView = null
        (view.parent as? ViewGroup)?.removeView(view)
        view.stopLoading()
        view.destroy()
    }

    @Suppress("SetJavaScriptEnabled")
    private fun ensureWebView(): WebView {
        webView?.let { return it }
        val view = WebView(context)
        configure(view)
        view.webViewClient = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            TornWebViewClient26(this)
        } else {
            TornWebViewClient(this)
        }
        view.webChromeClient = TornChromeClient(this)
        // The login popup shares the CookieManager jar with this view, so a
        // session created there still applies here as a first-party cookie.
        // Denying third-party cookies in the main view limits tracking by
        // embedded frames; the popup keeps them for OAuth providers.
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, false)
        webView = view
        return view
    }

    // The in-app Torn client is a full web app, so JavaScript is required.
    // The settings below lock it down: no file/content access, no mixed
    // content, no geolocation, no JS bridge, and Safe Browsing on API 26+.
    @Suppress("SetJavaScriptEnabled")
    private fun configure(view: WebView) {
        with(view.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true // Torn's UI needs localStorage
            @Suppress("DEPRECATION")
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = false
            displayZoomControls = false
            textZoom = 100
            mediaPlaybackRequiresUserGesture = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(true) // OAuth login popups (window.open)
            @Suppress("DEPRECATION")
            setGeolocationEnabled(false)
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = MOBILE_CHROME_UA
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            view.settings.safeBrowsingEnabled = true
        }
    }

    /** The popup is a login window: same engine settings, no app bridge. */
    @Suppress("SetJavaScriptEnabled")
    private fun configurePopup(view: WebView) {
        with(view.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            @Suppress("DEPRECATION")
            databaseEnabled = true
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            @Suppress("DEPRECATION")
            setGeolocationEnabled(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = MOBILE_CHROME_UA
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            view.settings.safeBrowsingEnabled = true
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
    }

    private companion object {
        const val TAG = "GameBrowser"
        const val IDLE_DESTROY_MS = 5 * 60 * 1000L
        const val MAP_OVERLAY_ASSET = "map_overlay.js"

        /**
         * A current mobile Chrome UA with the WebView markers removed.
         *
         * The app is a browser, so presenting itself as one is legitimate;
         * this avoids Torn/CDN edge rules that treat the "; wv" token as a
         * non-browser client (plan §6.1). It is not used to bypass any
         * access control — the player logs in normally.
         */
        const val MOBILE_CHROME_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36"
    }
}

/**
 * `WebViewClient` for API 24/25. `onRenderProcessGone` does not exist there,
 * so it lives in the API 26 subclass to keep this class loadable.
 */
private open class TornWebViewClient(
    private val session: BrowserSession,
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        if (BuildConfig.DEBUG) {
            Log.d(
                "GameBrowser",
                "shouldOverride url=${request.url} method=${request.method} " +
                    "mainFrame=${request.isForMainFrame} hasGesture=${request.hasGesture()}",
            )
        }
        // Subframes (Cloudflare Turnstile, embedded payments, …) must load in
        // place even when they are not Torn; only a top-level navigation can
        // leave the in-app browser.
        if (!request.isForMainFrame) return false
        val url = request.url.toString()
        if (TornUrls.isInternal(url)) return false
        session.openExternal(request.url)
        return true
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (BuildConfig.DEBUG) Log.d("GameBrowser", "pageStarted url=$url")
        session.onPageStarted(url)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        session.onPageFinished(url)
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        session.syncHistory()
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?,
    ) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true) session.onMainFrameError(error)
    }

    override fun onReceivedHttpError(
        view: WebView?,
        request: WebResourceRequest?,
        errorResponse: WebResourceResponse?,
    ) {
        super.onReceivedHttpError(view, request, errorResponse)
        // Log every 5xx before the main-frame filter (spurious-503 diagnosis):
        // the URL + content type say whether this was the document, a Torn
        // frame/fragment load, or a third party.
        val code = errorResponse?.statusCode ?: 0
        if (code >= 500) {
            val headers = errorResponse?.responseHeaders
            fun header(name: String): String? =
                headers?.entries?.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
            Log.w(
                "GameBrowser",
                "httpError code=$code reason=${errorResponse?.reasonPhrase} " +
                    "url=${request?.url} method=${request?.method} " +
                    "mainFrame=${request?.isForMainFrame} " +
                    "contentType=${errorResponse?.mimeType ?: header("Content-Type")} " +
                    "server=${header("Server")} retryAfter=${header("Retry-After")} cfRay=${header("cf-ray")}",
            )
        }
        if (request?.isForMainFrame == true) {
            session.onHttpError(request.url?.toString(), errorResponse)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
private class TornWebViewClient26(
    private val session: BrowserSession,
) : TornWebViewClient(session) {

    override fun onRenderProcessGone(
        view: WebView?,
        detail: RenderProcessGoneDetail?,
    ): Boolean {
        // Never crash the app with the renderer (plan §6.2).
        session.recoverAfterRendererGone()
        return true
    }
}

/** Client for the OAuth popup: every navigation stays inside the popup. */
private open class PopupWebViewClient(
    protected val session: BrowserSession,
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        session.trackPopupNavigation(request.url.toString())
        return false
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        session.trackPopupNavigation(url)
    }
}

@RequiresApi(Build.VERSION_CODES.O)
private class PopupWebViewClient26(
    session: BrowserSession,
) : PopupWebViewClient(session) {

    override fun onRenderProcessGone(
        view: WebView?,
        detail: RenderProcessGoneDetail?,
    ): Boolean {
        // The popup is disposable: close it instead of crashing the app.
        session.closePopup(reloadMain = false)
        return true
    }
}

private class PopupChromeClient(
    private val session: BrowserSession,
) : WebChromeClient() {

    override fun onCloseWindow(window: WebView?) {
        session.onPopupClosedByPage()
    }
}

private class TornChromeClient(
    private val session: BrowserSession,
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        session.onProgressChanged(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        session.onTitleChanged(title)
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?,
    ): Boolean = session.onShowFileChooser(filePathCallback, fileChooserParams)

    // `window.open` is only used by the OAuth login buttons; show it in a
    // short-lived dialog so Google/Apple sign-in can complete (plan §6.3).
    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?,
    ): Boolean {
        if (BuildConfig.DEBUG) {
            Log.d("GameBrowser", "onCreateWindow isUserGesture=$isUserGesture isDialog=$isDialog")
        }
        return session.onCreateWindow(resultMsg)
    }
}
