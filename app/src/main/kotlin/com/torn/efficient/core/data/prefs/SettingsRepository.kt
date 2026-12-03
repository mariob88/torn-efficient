package com.torn.efficient.core.data.prefs

import android.content.Context
import com.torn.efficient.core.api.TornApi
import com.torn.efficient.core.data.prefs.SecureKeyStore

/**
 * Holds the API key and the last validation result.
 *
 * Non-secret preferences (last-valid flag, timestamps) live in plain prefs; the
 * key itself lives in [SecureKeyStore].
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
    }
}