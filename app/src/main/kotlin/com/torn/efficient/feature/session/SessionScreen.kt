package com.torn.efficient.feature.session

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.UserStatus
import com.torn.efficient.ui.browser.FfScouterLinks
import com.torn.efficient.ui.browser.GameTarget
import com.torn.efficient.ui.browser.LocalGameLinks
import com.torn.efficient.ui.browser.ProjectLinks
import com.torn.efficient.ui.browser.openExternalUrl
import com.torn.efficient.ui.components.GithubIcon
import com.torn.efficient.ui.components.PlayerAvatar
import com.torn.efficient.ui.components.gameLink

@Composable
fun SessionScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
) {
    val vm: SessionViewModel = viewModel { SessionViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf(false) }

    // SEC-09: set FLAG_SECURE on the window while this screen is visible
    // to prevent screenshots/recordings of the API key.
    val window = LocalActivity.current?.window
    DisposableEffect(window) {
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // Issue #96: render exactly one identity row — the player
                    // header once the status has loaded, the generic header
                    // while connecting or loading.
                    val currentPlayer = player
                    if (state.hasKey && currentPlayer != null) {
                        PlayerHeader(player = currentPlayer)
                    } else {
                        Header(hasKey = state.hasKey)
                    }

                    if (!state.hasKey) {
                        ConnectContent(
                            input = input,
                            onInputChange = { input = it },
                            onSave = { vm.saveKey(input); input = "" },
                        )
                    } else {
                        KeyContent(
                            state = state,
                            onValidate = vm::validate,
                            onRemove = { confirmRemove = true },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        FfScouterSection(
                            state = state,
                            onToggle = vm::setFfScouterEnabled,
                            onSaveKey = vm::saveFfScouterKey,
                            onCheckKey = vm::checkFfScouterKey,
                            onRemoveKey = vm::clearFfScouterKey,
                        )
                    }

                    state.message?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (!state.secureStorageAvailable) {
                        Text(
                            "Secure storage is unavailable on this device. The API key will be kept " +
                                "only until the app closes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Text(
                        if (state.secureStorageAvailable) {
                            "Your key is stored encrypted with your device's Android Keystore — it is " +
                                "never sent anywhere except api.torn.com and never written to plain storage."
                        } else {
                            "The API key is kept in memory only on this device and will be lost when " +
                                "the app closes."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        ProjectFooter(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        )
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove key and local data?") },
            text = {
                Text(
                    "This deletes your API key, cached status and events, chain targets and " +
                        "notes, scheduled timers and notifications from this device. " +
                        "It cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.clearKey()
                        confirmRemove = false
                    },
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ProjectFooter(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { openExternalUrl(context, ProjectLinks.REPOSITORY) }) {
            Icon(
                imageVector = GithubIcon,
                contentDescription = "Open the GitHub repository",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        OutlinedButton(
            onClick = { openExternalUrl(context, ProjectLinks.DOCUMENTATION) },
            shape = RoundedCornerShape(50),
        ) {
            Text("Documentation")
        }
    }
}

/** Connected-view identity row: Torn avatar, name and level/rank. */
@Composable
private fun PlayerHeader(player: UserStatus) {
    val links = LocalGameLinks.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PlayerAvatar(
            name = player.name,
            imageUrl = player.avatarUrl,
            size = 64.dp,
            modifier = Modifier.gameLink(
                onClick = { links.open(GameTarget.Profile(player.playerId.toInt())) },
                onClickLabel = "Open Torn profile",
                shape = CircleShape,
            ),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = player.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append("Level ${player.level}")
                    player.rank?.let { append(" · $it") }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Header(hasKey: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.AccountCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp),
            )
        }
        Column {
            Text(
                text = "Account",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (hasKey) "Your key is connected" else "Connect to Torn",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ConnectContent(
    input: String,
    onInputChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            "Paste your Torn API key to get started. You can create one under your account " +
                "settings on the Torn website.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            label = { Text("API key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        PrimaryButton(
            text = "Save key",
            loading = false,
            enabled = input.isNotBlank(),
            onClick = onSave,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun KeyContent(
    state: SessionUiState,
    onValidate: () -> Unit,
    onRemove: () -> Unit,
) {
    val links = LocalGameLinks.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Masked key in a subtle inset surface, fixed-length bullet mask.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "API key",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = state.maskedKey,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        ValidityPill(validity = state.validity)

        PrimaryButton(
            text = "Re-validate",
            loading = state.validating,
            enabled = !state.validating,
            onClick = onValidate,
            modifier = Modifier.fillMaxWidth(),
        )

        TextButton(
            onClick = { links.open(GameTarget.ApiKeyPage) },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("Manage on Torn")
        }

        TextButton(
            onClick = onRemove,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("Remove key & local data")
        }
    }
}

/**
 * Opt-in third-party battle-stat estimates (ADR-009): toggle, the *second*
 * (FFScouter) key box and the check-key status line. Shown only with the main
 * Torn key connected; the FFScouter key is an independent encrypted entry.
 */
@Composable
private fun FfScouterSection(
    state: SessionUiState,
    onToggle: (Boolean) -> Unit,
    onSaveKey: (String) -> Unit,
    onCheckKey: () -> Unit,
    onRemoveKey: () -> Unit,
) {
    val context = LocalContext.current
    var ffInput by remember { mutableStateOf("") }
    var editingKey by remember { mutableStateOf(false) }
    var confirmRemoveKey by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Battle-stat estimates",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Third-party data from ffscouter.com — off by default",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = state.ffScouterEnabled, onCheckedChange = onToggle)
        }

        if (state.ffScouterEnabled) {
            Text(
                "When on, estimated battle stats are fetched from ffscouter.com for " +
                    "faction-war members and chain targets, and shown next to their " +
                    "names. This is third-party data, not Torn data. It needs its own " +
                    "FFScouter key, which is sent to ffscouter.com with those requests; " +
                    "your Torn key is never sent there.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val showEditor = editingKey || (state.ffScouterEnabled && !state.ffScouterHasKey)
        if (showEditor) {
            OutlinedTextField(
                value = ffInput,
                onValueChange = { ffInput = it },
                label = { Text(if (editingKey) "New FFScouter key" else "FFScouter key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryButton(
                text = if (editingKey) "Save new key" else "Save FFScouter key",
                loading = false,
                enabled = ffInput.isNotBlank(),
                onClick = {
                    onSaveKey(ffInput)
                    ffInput = ""
                    editingKey = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (editingKey) {
                TextButton(
                    onClick = {
                        editingKey = false
                        ffInput = ""
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("Cancel")
                }
            }
        } else if (state.ffScouterHasKey) {
            if (state.ffScouterEnabled) {
                Text(
                    text = ffScouterStatusLine(
                        hasKey = state.ffScouterHasKey,
                        status = state.ffScouterStatus,
                        error = state.ffScouterError,
                        checkedAtMs = state.ffScouterCheckedAt,
                        nowMs = System.currentTimeMillis(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(
                    onClick = onCheckKey,
                    enabled = !state.ffScouterChecking,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(if (state.ffScouterChecking) "Checking…" else "Check key")
                }
            } else {
                Text(
                    "FFScouter key stored",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(onClick = {
                    ffInput = ""
                    editingKey = true
                }) {
                    Text("Change key")
                }
                TextButton(
                    onClick = { confirmRemoveKey = true },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Remove key")
                }
            }
        }

        if (state.ffScouterEnabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { openExternalUrl(context, FfScouterLinks.REGISTER) }) {
                    Text("Register at ffscouter.com")
                }
                TextButton(onClick = { openExternalUrl(context, FfScouterLinks.PRIVACY) }) {
                    Text("Data policy")
                }
            }
        }
    }

    if (confirmRemoveKey) {
        AlertDialog(
            onDismissRequest = { confirmRemoveKey = false },
            title = { Text("Remove FFScouter key?") },
            text = {
                Text(
                    "Estimated battle stats will stop working until a new FFScouter key " +
                        "is added. The stored key and its check status will be deleted. " +
                        "Your Torn API key and local Torn data are not affected."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveKey()
                        confirmRemoveKey = false
                        editingKey = false
                        ffInput = ""
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveKey = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 20.dp,
            vertical = 12.dp,
        ),
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        Crossfade(targetState = loading, label = "primary-button-content") { isLoading ->
            if (isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Text("Validating…")
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(text)
                }
            }
        }
    }
}

@Composable
private fun ValidityPill(validity: Boolean?) {
    val (label, dotColor, textColor) = when (validity) {
        true -> Triple("Valid", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
        false -> Triple("Rejected by Torn", MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error)
        null -> Triple("Not verified", MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(label, style = MaterialTheme.typography.labelLarge, color = textColor)
    }
}