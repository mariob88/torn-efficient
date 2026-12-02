package com.torn.efficient.core.data.prefs

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore

/**
 * API key storage backed by Android Keystore (EncryptedSharedPreferences).
 * The key is never written to plain prefs, never logged, never in code
 * (AGENTS.md §4, possible-implementation.md "Secrets").
 *
 * Keystore-backed files can become unreadable after an OS update or a backup
 * restore: the ciphertext survives but the Keystore master key does not. That
 * used to crash the app on the first frame, so creation is self-healing: drop
 * the stale file/key pair and start over. If the Keystore itself is unusable,
 * the app still starts and keeps the key in memory for this session.
 */
class SecureKeyStore(context: Context) {

    private val appContext = context.applicationContext

    /** Null when the device Keystore cannot provide secure storage at all. */
    @Volatile
    private var prefs: SharedPreferences? = openOrNull()

    /** Session-only fallback used when [prefs] is null. */
    @Volatile
    private var memoryKey: String? = null

    /** False means the key will not survive a process restart. */
    val isAvailable: Boolean get() = prefs != null

    var apiKey: String?
        get() = readKey()
        set(value) = writeKey(value)

    fun clear() {
        val current = prefs
        if (current != null) {
            runCatching { current.edit().clear().apply() }
                .onFailure { Log.w(TAG, "Could not clear secure prefs", it) }
        }
        memoryKey = null
    }

    private fun readKey(): String? {
        val current = prefs ?: return memoryKey
        return try {
            current.getString(KEY_API, null)?.takeIf { it.isNotBlank() } ?: memoryKey
        } catch (e: Exception) {
            Log.w(TAG, "Stored API key is unreadable; resetting secure storage", e)
            resetConnection()
            memoryKey
        }
    }

    private fun writeKey(value: String?) {
        val trimmed = value?.trim()?.takeIf { it.isNotBlank() }
        val current = prefs
        if (current == null) {
            memoryKey = trimmed
            return
        }
        try {
            if (trimmed == null) current.edit().remove(KEY_API).apply()
            else current.edit().putString(KEY_API, trimmed).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Could not persist API key; keeping it in memory", e)
            memoryKey = trimmed
            resetConnection()
        }
    }

    /** Rebuild the encrypted prefs after a failure; keep the session key. */
    @Synchronized
    private fun resetConnection() {
        reset()
        prefs = openOrNull()
    }

    private fun openOrNull(): SharedPreferences? = try {
        open()
    } catch (first: Exception) {
        Log.w(TAG, "Secure prefs unreadable; resetting Keystore state", first)
        reset()
        try {
            open()
        } catch (second: Exception) {
            Log.w(TAG, "Secure storage unavailable; API key will not persist", second)
            null
        }
    }

    private fun open(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    /**
     * The encrypted prefs file and the Keystore master key must be replaced
     * together; keeping either half only reproduces the failure.
     */
    private fun reset() {
        appContext.deleteSharedPreferences(FILE_NAME)
        runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE)
                .apply { load(null) }
                .deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
        }
    }

    companion object {
        private const val TAG = "SecureKeyStore"
        private const val FILE_NAME = "torn_secure_prefs"
        private const val KEY_API = "torn_api_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
