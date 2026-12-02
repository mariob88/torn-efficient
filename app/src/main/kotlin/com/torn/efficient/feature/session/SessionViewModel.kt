package com.torn.efficient.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.InvalidKeyException
import com.torn.efficient.core.api.NetworkException
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.notif.RefreshScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
        // Kick off an immediate refresh so the status screen populates without waiting.
        RefreshScheduler.refreshNow(context)
        validate()
    }

    fun clearKey() {
        settings.clearKey()
        _state.update { SessionUiState() }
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

    /** Friendly wording for a failed verification; mirrors `StatusViewModel.describe`. */
    private fun describeValidationFailure(error: Throwable): String =
        when (error) {
            is NetworkException -> "Couldn't reach Torn. Your key is saved — verify again when you're back online."
            is InvalidKeyException -> "Key was rejected by Torn."
            else -> "Couldn't verify the key (${error.message ?: "unknown error"}). It remains saved."
        }

    private fun mask(key: String?): String {
        if (key.isNullOrBlank()) return ""
        return if (key.length <= 8) "•".repeat(key.length)
        else key.take(3) + "•".repeat(key.length - 6) + key.takeLast(3)
    }
}