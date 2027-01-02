package com.torn.efficient.core.data.prefs

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore

/**
 * API key storage backed by Android Keystore (EncryptedSharedPreferences).
 * Holds two independent keys — the Torn API key and the FFScouter key — in
 * separate entries of the same encrypted file. Keys are never written to plain
 * prefs, never logged, never in code (AGENTS.md §4 — no secrets in the repo).
 *
 * Keystore-backed files can become unreadable after an OS update or a backup
 * restore: the ciphertext survives but the Keystore master key does not. That
 * used to crash the app on the first frame, so creation is self-healing: drop
 * the stale file/key pair and start over. If the Keystore itself is unusable,
 * the app still starts and keeps the keys in memory for this session.
 */
class SecureKeyStore(context: Context) {

    private val appContext = context.applicationContext

    /** Null when the device Keystore cannot provide secure storage at all. */
    @Volatile
    private var prefs: SharedPreferences? = openOrNull()

    /** Session-only fallback used when [prefs] is null. */
    @Volatile
    private var memoryApiKey: String? = null

    @Volatile
    private var memoryFfScouterKey: String? = null

    /** False means the keys will not survive a process restart. */
    val isAvailable: Boolean get() = prefs != null

    /** The Torn API key, as configured in the account tab. */
    var apiKey: String?
        get() = readKey(KEY_API, memoryApiKey)
        set(value) {
            memoryApiKey = value?.trim()?.takeIf { it.isNotBlank() }
            writeKey(KEY_API, value)
        }

    /**
     * The FFScouter key — a *different* key, registered at ffscouter.com
     * (two-key model, ADR-009). Never falls back to [apiKey]: the two
     * credentials are independent.
     */
    var ffScouterKey: String?
        get() = readKey(KEY_FFSCOUTER, memoryFfScouterKey)
        set(value) {
            memoryFfScouterKey = value?.trim()?.takeIf { it.isNotBlank() }
            writeKey(KEY_FFSCOUTER, value)
        }

    fun clear() {
        val current = prefs
        if (current != null) {
            runCatching { current.edit { clear() } }
                .onFailure { Log.w(TAG, "Could not clear secure prefs", it) }
        }
        memoryApiKey = null
        memoryFfScouterKey = null
    }

    private fun readKey(name: String, memory: String?): String? {
        val current = prefs ?: return memory
        return try {
            current.getString(name, null)?.takeIf { it.isNotBlank() } ?: memory
        } catch (e: Exception) {
            Log.w(TAG, "Stored API key is unreadable; resetting secure storage", e)
            resetConnection()
            memory
        }
    }

    private fun writeKey(name: String, value: String?) {
        val trimmed = value?.trim()?.takeIf { it.isNotBlank() }
        val current = prefs
        if (current == null) return
        try {
            current.edit {
                if (trimmed == null) remove(name) else putString(name, trimmed)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not persist API key; keeping it in memory", e)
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
        private const val KEY_FFSCOUTER = "ffscouter_api_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
