package com.torn.efficient.ui.browser

/**
 * Decides whether a recorded 5xx response should surface the browser error
 * card once a page finishes.
 *
 * A page that finished and rendered is not an error: Torn (behind
 * Cloudflare) answers some requests — notably profile pages — with a 503
 * *status* but the full real page as the body, and background fetches
 * triggered by touching/scrolling player rows can be classified as
 * main-frame without being a navigation at all. Carding on the response
 * alone overlays a working page.
 *
 * The card shows only when the 5xx *was* the finished document **and** the
 * page has no usable title (nothing rendered).
 *
 * @param pendingUrl URL of the recorded 5xx response, or null if none.
 * @param finishedUrl URL reported by `onPageFinished` for the document.
 * @param title the session title captured for the finished page.
 */
internal fun shouldShowHttpCard(pendingUrl: String?, finishedUrl: String?, title: String): Boolean =
    pendingUrl != null && pendingUrl == finishedUrl && title.isBlank()
