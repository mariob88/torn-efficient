package com.torn.efficient.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.ErrorMessages
import com.torn.efficient.core.api.NetworkException
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.core.notif.RefreshScheduler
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
    }

    private fun refreshLocal() {
        _state.update {
            it.copy(
                hasKey = settings.hasKey,
                maskedKey = mask(settings.apiKey()),
                validity = settings.keyValid,
                lastValidatedAt = settings.lastValidatedAt,
                secureStorageAvailable = settings.secureStorageAvailable,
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
