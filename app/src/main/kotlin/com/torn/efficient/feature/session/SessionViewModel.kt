package com.torn.efficient.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.api.NetworkException
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.FfScouterKeyStatus
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.notif.RefreshScheduler
import com.torn.efficient.ui.Formatting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionUiState(
    val hasKey: Boolean = false,
    val maskedKey: String = "",
    val validity: Boolean? = null,      // null = not yet checked
    val validating: Boolean = false,
    val lastValidatedAt: Long = 0,
    val message: String? = null,
    val secureStorageAvailable: Boolean = true,
    // --- FFScouter opt-in (ADR-009, two-key model) ---
    val ffScouterEnabled: Boolean = false,
    val ffScouterHasKey: Boolean = false,
    val ffScouterChecking: Boolean = false,
    val ffScouterStatus: FfScouterKeyStatus? = null,   // last successful check-key
    val ffScouterCheckedAt: Long = 0,                  // epoch ms; 0 = never
    val ffScouterError: String? = null,
)

class SessionViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val settings = container.settingsRepository()

    /**
     * Cached status snapshot, used for the connected-view identity row
     * (avatar, name, level/rank). Null until a refresh has written the row.
     */
    val player: StateFlow<UserStatus?> = container.statusRepository().observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Application context (from ServiceContainer) — safe to hold in a ViewModel.
    @Suppress("StaticFieldLeak")
    private val context = container.appContext()

    private val _state = MutableStateFlow(SessionUiState())
    val state: StateFlow<SessionUiState> = _state

    init {
        refreshLocal()
        // The opt-in is on and a key is stored: refresh the check-key status
        // line on entry (one lightweight call, well inside FFScouter's 20/min).
        if (settings.ffScouterEnabled && !settings.ffScouterKey.isNullOrBlank()) {
            checkFfScouterKey()
        }
    }

    private fun refreshLocal() {
        _state.update {
            it.copy(
                hasKey = settings.hasKey,
                maskedKey = mask(settings.apiKey()),
                validity = settings.keyValid,
                lastValidatedAt = settings.lastValidatedAt,
                secureStorageAvailable = settings.secureStorageAvailable,
                ffScouterEnabled = settings.ffScouterEnabled,
                ffScouterHasKey = !settings.ffScouterKey.isNullOrBlank(),
                ffScouterCheckedAt = settings.ffScouterCheckedAt,
            )
        }
    }

    fun saveKey(key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return
        settings.saveKey(trimmed)
        refreshLocal() // New key: validity resets to "not verified".
        _state.update { it.copy(message = "Key saved.") }
        // Re-arm the periodic safety net (a previous "Remove key" cancels it)
        // and kick off an immediate refresh so the status screen populates.
        RefreshScheduler.schedulePeriodic(context)
        RefreshScheduler.refreshNow(context)
        validate()
    }

    fun clearKey() {
        // Drop the key first: RefreshWorker self-gates on hasKey, so an
        // in-flight refresh cannot write new data after the purge.
        settings.clearKey()
        _state.update {
            it.copy(
                hasKey = false,
                maskedKey = "",
                validity = null,
                validating = false,
                lastValidatedAt = 0,
                message = null,
                // SEC-11: "Remove key" wipes the whole encrypted file — both
                // keys — and the plain prefs, so the FFScouter opt-in state
                // (toggle, checked-at) is gone with them.
                ffScouterEnabled = false,
                ffScouterHasKey = false,
                ffScouterStatus = null,
                ffScouterChecking = false,
                ffScouterCheckedAt = 0,
                ffScouterError = null,
            )
        }
        // The purge runs on the application scope, not viewModelScope: leaving
        // the Account tab must not cancel a data deletion halfway through.
        container.scope().launch {
            try {
                // SEC-11: cached status, events, chain targets/notes, pending
                // refresh work, notifications and timers all go with the key.
                container.localDataPurger().purge()
                _state.update { it.copy(message = "Key removed and local data deleted.") }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _state.update {
                    it.copy(message = "Key removed. Some cached data could not be deleted.")
                }
            }
            refreshLocal()
        }
    }

    // --- FFScouter opt-in (ADR-009) ---------------------------------------

    /**
     * Flip the third-party estimates opt-in. Turning it on with a key already
     * stored immediately refreshes the check-key status line; turning it off
     * only gates the estimates (the stored key stays, so re-enabling is
     * friction-free — use [clearFfScouterKey] to remove it, or "Remove key &
     * local data" to wipe the Torn key and everything else too).
     */
    fun setFfScouterEnabled(enabled: Boolean) {
        settings.ffScouterEnabled = enabled
        _state.update { it.copy(ffScouterStatus = null, ffScouterError = null) }
        refreshLocal()
        if (enabled) checkFfScouterKey()
    }

    /** Store the user's FFScouter key (a credential *separate* from the Torn one) and check it. */
    fun saveFfScouterKey(key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) {
            clearFfScouterKey()
            return
        }
        // Replacing a key invalidates the old check result and cached estimates.
        settings.clearFfScouterKey()
        settings.ffScouterKey = trimmed
        container.ffScouterRepository().clear()
        _state.update {
            it.copy(
                ffScouterStatus = null,
                ffScouterCheckedAt = 0,
                ffScouterError = null,
            )
        }
        refreshLocal()
        checkFfScouterKey()
    }

    /** Remove the stored FFScouter key without touching the Torn key or local Torn data. */
    fun clearFfScouterKey() {
        settings.clearFfScouterKey()
        container.ffScouterRepository().clear()
        _state.update {
            it.copy(
                ffScouterHasKey = false,
                ffScouterStatus = null,
                ffScouterChecking = false,
                ffScouterCheckedAt = 0,
                ffScouterError = null,
            )
        }
        refreshLocal()
    }

    /**
     * Run `/check-key` against the stored FFScouter key and update the status
     * line. Never throws out of the coroutine: FFScouter failures read as a
     * status-line message ([ErrorMessages.forFfScouter]), never as a crash.
     */
    fun checkFfScouterKey() {
        if (!settings.ffScouterEnabled || settings.ffScouterKey.isNullOrBlank()) return
        _state.update { it.copy(ffScouterChecking = true) }
        viewModelScope.launch {
            try {
                val status = container.ffScouterRepository().keyStatus()
                if (status == null) {
                    // Feature gated off between the guard and the call; nothing to show.
                    _state.update { it.copy(ffScouterChecking = false) }
                } else {
                    val now = System.currentTimeMillis()
                    settings.ffScouterCheckedAt = now
                    _state.update {
                        it.copy(
                            ffScouterChecking = false,
                            ffScouterStatus = status,
                            ffScouterCheckedAt = now,
                            ffScouterError = null,
                        )
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _state.update {
                    it.copy(ffScouterChecking = false, ffScouterError = ErrorMessages.forFfScouter(error))
                }
            }
        }
    }

    fun validate() {
        if (!settings.hasKey) return
        _state.update { it.copy(validating = true) }
        viewModelScope.launch {
            // Only `InvalidKeyException` is converted to `false` inside the API
            // layer — any other failure (network, rate limit, timeout) must not
            // escape the coroutine, or the app crashes right after the key save.
            try {
                val valid = settings.validateAndUpdate()
                _state.update {
                    it.copy(
                        validating = false,
                        validity = valid,
                        lastValidatedAt = settings.lastValidatedAt,
                        message = if (valid) "Key is valid." else "Key was rejected by Torn.",
                    )
                }
            } catch (cancellation: CancellationException) {
                // Never swallow cancellation: the ViewModel is going away.
                throw cancellation
            } catch (error: Exception) {
                // The key is already persisted; only the verification failed.
                _state.update {
                    it.copy(validating = false, message = describeValidationFailure(error))
                }
            }
        }
    }

    /** Friendly wording for a failed verification; mirrors `ErrorMessages.forSession`. */
    private fun describeValidationFailure(error: Throwable): String = ErrorMessages.forSession(error)

    private fun mask(key: String?): String {
        if (key.isNullOrBlank()) return ""
        // SEC-13: fixed 16-char mask regardless of real length.
        return "\u2022".repeat(16)
    }
}

/**
 * The one-line FFScouter status on the Account tab: what the last check-key
 * said, plus when it was checked. Pure so it is unit-testable
 * (`FfScouterStatusLineTest`); [Formatting] handles the relative time.
 */
internal fun ffScouterStatusLine(
    hasKey: Boolean,
    status: FfScouterKeyStatus?,
    error: String?,
    checkedAtMs: Long,
    nowMs: Long,
): String {
    // A failed check reads as its own message (see ErrorMessages.forFfScouter);
    // no timestamp is appended, the old one would contradict it.
    error?.let { return it }
    val base = when {
        !hasKey -> "No FFScouter key stored yet."
        status == null -> "Not checked yet."
        !status.registered -> "Not registered with FFScouter yet."
        status.premium -> {
            val until = status.premiumExpiresAt
                ?.takeIf { it > 0 }
                ?.let { " until ${Formatting.dateTime(it, nowMs)}" }
                ?: ""
            "Registered · Premium$until"
        }
        else -> "Registered · Free"
    }
    return if (checkedAtMs > 0) "$base · checked ${Formatting.relative(checkedAtMs / 1000, nowMs)}" else base
}
