package com.torn.efficient.ui.browser

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.net.toUri
import com.torn.efficient.BuildConfig

private const val TAG = "ExternalLinks"

/** Project pages linked from the app itself (Account footer). */
object ProjectLinks {
    const val REPOSITORY = "https://github.com/mariob88/torn-efficient"
    const val DOCUMENTATION = "https://mariob88.github.io/torn-efficient/"
}

/**
 * FFScouter pages linked from the Account tab's opt-in section (ADR-009).
 * Sign-up is the homepage's "get started" form; privacy is the data policy
 * the opt-in disclosure points at.
 */
object FfScouterLinks {
    const val REGISTER = "https://ffscouter.com/#get-started"
    const val PRIVACY = "https://ffscouter.com/privacy"
}

/**
 * Hands a non-Torn URL to the system browser.
 *
 * A device without a browser (Waydroid) throws [ActivityNotFoundException]; it
 * is swallowed on purpose, the same way the in-app browser handles links that
 * leave torn.com — a missing browser must never crash the app.
 */
fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri())
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        if (BuildConfig.DEBUG) Log.d(TAG, "No browser installed for $url")
    } catch (_: SecurityException) {
        if (BuildConfig.DEBUG) Log.d(TAG, "Blocked while opening $url")
    }
}
