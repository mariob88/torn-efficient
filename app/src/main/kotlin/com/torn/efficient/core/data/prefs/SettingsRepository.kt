package com.torn.efficient.core.data.prefs

import android.content.Context
import androidx.core.content.edit
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.data.prefs.SecureKeyStore

/**
 * Holds the API key and the last validation result, plus a few non-secret
 * tuning knobs (chain watcher watch faction / poll interval / alert bitmask).
 *
 * Non-secret preferences (last-valid flag, timestamps, watch settings) live in
 * plain prefs; the key itself lives in [SecureKeyStore].
 */
class SettingsRepository(
    context: Context,
    private val api: TornApi,
) {
    private val secure = SecureKeyStore(context)
    private val plain = context.getSharedPreferences("torn_settings", Context.MODE_PRIVATE)

    val hasKey: Boolean get() = !secure.apiKey.isNullOrBlank()

    /** False when the device Keystore is unusable and the key is session-only. */
    val secureStorageAvailable: Boolean get() = secure.isAvailable

    fun apiKey(): String? = secure.apiKey

    fun saveKey(key: String) {
        secure.apiKey = key
        // A fresh key is "not verified yet", not "rejected": drop the cached
        // result instead of storing `false`, so an offline save does not come
        // back as "Rejected by Torn" after a restart.
        plain.edit().remove(KEY_VALID).remove(KEY_VALIDATED_AT).apply()
    }

    fun clearKey() {
        secure.clear()
        plain.edit().clear().apply()
    }

    /** Last known validity: null = never checked, true/false otherwise. */
    var keyValid: Boolean?
        get() = if (plain.contains(KEY_VALID)) plain.getBoolean(KEY_VALID, false) else null
        set(value) {
            if (value == null) plain.edit().remove(KEY_VALID).apply()
            else plain.edit().putBoolean(KEY_VALID, value).apply()
        }

    var lastValidatedAt: Long
        get() = plain.getLong(KEY_VALIDATED_AT, 0L)
        set(value) = plain.edit().putLong(KEY_VALIDATED_AT, value).apply()

    // ---- Chain watcher settings (chain-redesign plan §5.1) ----

    /** Faction the watcher monitors; 0 = "my faction" resolved lazily. */
    var chainWatchFactionId: Long
        get() = plain.getLong(KEY_WATCH_FACTION_ID, 0L)
        set(value) = plain.edit().putLong(KEY_WATCH_FACTION_ID, value).apply()

    /** Watcher poll interval in ms. 0 = "not chosen yet" → 15 s default. */
    var chainPollIntervalMs: Long
        get() = plain.getLong(KEY_WATCH_INTERVAL_MS, 0L)
        set(value) = plain.edit().putLong(KEY_WATCH_INTERVAL_MS, value).apply()

    /** Bitmask of fired alert thresholds (bit position per `ChainThreshold.maskOf`); 0 = nothing fired yet. */
    var chainAlertFiredMask: Int
        get() = plain.getInt(KEY_WATCH_ALERT_FIRED, 0)
        set(value) = plain.edit().putInt(KEY_WATCH_ALERT_FIRED, value).apply()

    /**
     * Chain id of the last live chain the watcher saw (0 = none). Together
     * with [chainAlertFiredMask] this rebuilds the alert machine's memory on
     * watcher start, so thresholds do not re-fire after a restart mid-chain.
     */
    var chainWatchLastChainId: Long
        get() = plain.getLong(KEY_WATCH_LAST_CHAIN_ID, 0L)
        set(value) = plain.edit().putLong(KEY_WATCH_LAST_CHAIN_ID, value).apply()

    /**
     * Last advanced-search filter set (JSON, see `SearchFilters.encodeQuery`),
     * restored when the add-players search sheet opens (plan §5.8).
     */
    var chainLastSearchFilters: String
        get() = plain.getString(KEY_LAST_SEARCH_FILTERS, "") ?: ""
        set(value) = plain.edit().putString(KEY_LAST_SEARCH_FILTERS, value).apply()

    /**
     * Opt-in for the FFScouter estimates (third-party data). **False by
     * default**: enabling it also requires an FFScouter key ([ffScouterKey]),
     * so the user must ask for it. Read on every FFScouter call
     * ([com.torn.efficient.core.data.repo.FfScouterRepository]) so flipping it
     * takes effect immediately.
     */
    var ffScouterEnabled: Boolean
        get() = plain.getBoolean(FFSCOUTER_ENABLED, false)
        set(value) = plain.edit().putBoolean(FFSCOUTER_ENABLED, value).apply()

    /**
     * The FFScouter key — a credential *separate* from the Torn API key
     * (two-key model, ADR-009): registered at ffscouter.com, stored as its
     * own encrypted entry. Null/blank until the user pastes one in the
     * account tab; the estimates stay off without it.
     */
    var ffScouterKey: String?
        get() = secure.ffScouterKey
        set(value) {
            secure.ffScouterKey = value
        }

    /**
     * Epoch ms of the last successful FFScouter check-key (account tab's
     * status line); 0 = never checked. Plain pref, so "Remove key" wipes it
     * together with [ffScouterEnabled].
     */
    var ffScouterCheckedAt: Long
        get() = plain.getLong(FFSCOUTER_CHECKED_AT, 0L)
        set(value) = plain.edit().putLong(FFSCOUTER_CHECKED_AT, value).apply()

    /** True once the Android 13+ notification permission was requested for a stock alert. */
    var stockAlertPermissionAsked: Boolean
        get() = plain.getBoolean(STOCK_ALERT_PERMISSION_ASKED, false)
        set(value) = plain.edit { putBoolean(STOCK_ALERT_PERMISSION_ASKED, value) }

    /**
     * Explicitly remove the stored FFScouter key and its check timestamp.
     * Leaves [ffScouterEnabled] and the Torn API key/data untouched; callers
     * also drop cached estimates through `FfScouterRepository.clear()`.
     */
    fun clearFfScouterKey() {
        secure.ffScouterKey = null
        plain.edit().remove(FFSCOUTER_CHECKED_AT).apply()
    }

    /**
     * Validate the stored key against the API, cache the result.
     * Returns true when valid. Cheap: one `basic` call through the governor.
     */
    suspend fun validateAndUpdate(): Boolean {
        val valid = api.validateKey()
        keyValid = valid
        lastValidatedAt = System.currentTimeMillis()
        return valid
    }

    companion object {
        private const val KEY_VALID = "key_valid"
        private const val KEY_VALIDATED_AT = "key_validated_at"
        private const val KEY_WATCH_FACTION_ID = "chain_watch_faction_id"
        private const val KEY_WATCH_INTERVAL_MS = "chain_watch_interval_ms"
        private const val KEY_WATCH_ALERT_FIRED = "chain_watch_alert_fired"
        private const val KEY_WATCH_LAST_CHAIN_ID = "chain_watch_last_chain_id"
        private const val KEY_LAST_SEARCH_FILTERS = "chain_last_search_filters"
        private const val FFSCOUTER_ENABLED = "ffscouter_enabled"
        private const val FFSCOUTER_CHECKED_AT = "ffscouter_checked_at"
        private const val STOCK_ALERT_PERMISSION_ASKED = "stock_alert_permission_asked"
    }
}