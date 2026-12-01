package com.torn.efficient.core.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * API key storage backed by Android Keystore (EncryptedSharedPreferences).
 * The key is never written to plain prefs, never logged, never in code
 * (AGENTS.md §4, possible-implementation.md "Secrets").
 */
class SecureKeyStore(context: Context) {

    private val prefs: SharedPreferences = run {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    var apiKey: String?
        get() = prefs.getString(KEY_API, null)?.takeIf { it.isNotBlank() }
        set(value) {
            if (value.isNullOrBlank()) prefs.edit().remove(KEY_API).apply()
            else prefs.edit().putString(KEY_API, value.trim()).apply()
        }

    fun clear() = prefs.edit().clear().apply()

    companion object {
        private const val FILE_NAME = "torn_secure_prefs"
        private const val KEY_API = "torn_api_key"
    }
}