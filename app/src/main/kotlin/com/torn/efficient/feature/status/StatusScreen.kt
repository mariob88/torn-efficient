package com.torn.efficient.feature.status

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.DetentionKind
import com.torn.efficient.feature.status.StatusUiState.Loading
import com.torn.efficient.feature.status.StatusUiState.NotSignedIn
import com.torn.efficient.feature.status.StatusUiState.Ready
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.rememberClock
import com.torn.efficient.ui.components.KeyValueRow
import com.torn.efficient.ui.components.SectionCard
import com.torn.efficient.ui.components.StatBar
import com.torn.efficient.ui.components.EmptyState
import com.torn.efficient.ui.theme.EnergyColor
import com.torn.efficient.ui.theme.HealthColor
import com.torn.efficient.ui.theme.HappyColor
import com.torn.efficient.ui.theme.NerveColor

@Composable
fun StatusScreen(
    container: ServiceContainer,
    modifier: Modifier = Modifier,
    onGoToAccount: () -> Unit = {},
) {
    val vm = rememberViewModel(container)
    val state by vm.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state is Ready && (state as Ready).refreshing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.size(8.dp))
                Text("Refreshing…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        when (val st = state) {
            is NotSignedIn -> EmptyState(
                icon = Icons.Filled.AccountCircle,
                title = "Not signed in",
                text = "Sign in with your Torn API key to see your status.",
                action = { Button(onClick = onGoToAccount) { Text("Open Account") } },
            )

            is Loading -> EmptyState(
                icon = Icons.Filled.AccountCircle,
                title = "Loading",
                text = "Fetching your status…",
            )

            is Ready -> {
                if (st.status == null) {
                    EmptyState(
                        icon = Icons.Filled.Warning,
                        title = "No data yet",
                        text = "Wait for the first sync, or refresh manually.",
                        action = { Button(onClick = { vm.refresh() }) { Text("Refresh") } },
                    )
                } else {
                    StatusBody(st = st, onRetry = { vm.refresh() })
                }
            }
        }
    }
}

@Composable
private fun StatusBody(st: Ready, onRetry: () -> Unit) {
    val status = st.status!!
    val now = rememberClock(active = hasActiveCountdown(st))

    // Identity header: name, level / rank / chain, money.
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(status.name, style = MaterialTheme.typography.headlineSmall)
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SuggestionChip(onClick = {}, label = { Text("Level ${Formatting.number(status.level)}") })
            status.rank?.let { SuggestionChip(onClick = {}, label = { Text(it) }) }
            if (status.chain > 0) {
                SuggestionChip(onClick = {}, label = { Text("Chain x${status.chain}") })
            }
        }
        Text(
            Formatting.money(status.money),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 8.dp),
        )
    }

    SectionCard(title = "Bars") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            StatBar("Energy", status.energy, status.maxEnergy, EnergyColor, trailing = energyCountdown(st, now))
            StatBar("Nerve", status.nerve, status.maxNerve, NerveColor, trailing = nerveCountdown(st, now))
            StatBar("Health", status.health, status.maxHealth, HealthColor)
            StatBar("Happy", status.happy, status.maxHappy, HappyColor)
        }
    }

    if (st.detention != null) {
        SectionCard(
            title = if (st.detention.kind == DetentionKind.HOSPITAL) "In hospital" else "In jail",
            tint = MaterialTheme.colorScheme.error,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.size(8.dp))
                Text(st.detention.status, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                "Revive / bail actions arrive in a later version (v2).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    status.job?.let { job ->
        if (job.name != null || job.position != null) {
            SectionCard(title = "Job") {
                job.name?.let { KeyValueRow("Current", it) }
                job.position?.let { KeyValueRow("Position", it) }
            }
        }
    }

    status.travel?.let { travel ->
        val arriving = travel.arrived != null && travel.arrived * 1000L > now
        SectionCard(title = "Travel") {
            travel.destination?.let { KeyValueRow("Destination", it) }
            if (arriving) {
                KeyValueRow("Arrives", Formatting.countdownFrom(travel.arrived, now) ?: "any moment")
            } else {
                KeyValueRow("Status", "In Torn")
            }
        }
    }

    st.error?.let {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        Button(onClick = onRetry) { Text("Retry") }
    }
}

private fun hasActiveCountdown(st: Ready): Boolean {
    val s = st.status ?: return false
    return (s.energy < s.maxEnergy) || (s.nerve < s.maxNerve) ||
        (s.travel?.arrived ?: 0L) > 0L
}

@Composable
private fun energyCountdown(st: Ready, now: Long): String? {
    val s = st.status ?: return null
    if (s.energy >= s.maxEnergy) return "full"
    val missing = s.maxEnergy - s.energy
    val seconds = missing.toLong() * s.energySecondsPerPoint
    return Formatting.countdownFrom((now / 1000) + seconds, now)
}

@Composable
private fun nerveCountdown(st: Ready, now: Long): String? {
    val s = st.status ?: return null
    if (s.nerve >= s.maxNerve) return "full"
    val missing = s.maxNerve - s.nerve
    val seconds = missing.toLong() * s.nerveSecondsPerPoint
    return Formatting.countdownFrom((now / 1000) + seconds, now)
}

@Composable
private fun rememberViewModel(container: ServiceContainer) =
    viewModel {
        StatusViewModel(container)
    }
