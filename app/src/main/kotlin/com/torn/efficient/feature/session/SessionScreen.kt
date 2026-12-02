package com.torn.efficient.feature.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.ui.components.KeyValueRow
import com.torn.efficient.ui.components.SectionCard

@Composable
fun SessionScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
) {
    val vm: SessionViewModel = viewModel { SessionViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!state.hasKey) {
            SectionCard(title = "Connect to Torn") {
                Text(
                    "Paste your Torn API key to get started. You can create one under your " +
                        "account settings on the Torn website.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("API key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { vm.saveKey(input); input = "" },
                    enabled = input.isNotBlank(),
                ) {
                    Text("Save key")
                }
            }
        } else {
            SectionCard(title = "API key") {
                KeyValueRow("Key", state.maskedKey)
                ValidityRow(state = state)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { vm.validate() },
                        enabled = !state.validating,
                    ) {
                        if (state.validating) {
                            CircularProgressIndicator(Modifier.height(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Re-validate")
                        }
                    }
                    TextButton(onClick = { vm.clearKey() }) { Text("Remove") }
                }
            }
        }

        state.message?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (!state.secureStorageAvailable) {
            Text(
                "Secure storage is unavailable on this device. The API key will be kept " +
                    "only until the app closes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Text(
            if (state.secureStorageAvailable) {
                "Your key is stored encrypted with your device's Android Keystore — it is never " +
                    "sent anywhere except api.torn.com and never written to plain storage."
            } else {
                "The API key is kept in memory only on this device and will be lost when the app closes."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ValidityRow(state: SessionUiState) {
    val (label, color) = when (state.validity) {
        true -> "Valid" to MaterialTheme.colorScheme.primary
        false -> "Rejected by Torn" to MaterialTheme.colorScheme.error
        null -> "Not verified" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(label, style = MaterialTheme.typography.bodyMedium, color = color)
}
