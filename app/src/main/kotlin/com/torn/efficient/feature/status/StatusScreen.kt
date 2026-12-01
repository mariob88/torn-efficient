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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.GameRules
import com.torn.efficient.core.model.DetentionKind
import com.torn.efficient.feature.status.StatusUiState.Ready
import com.torn.efficient.feature.status.StatusUiState.NotSignedIn
import com.torn.efficient.feature.status.StatusUiState.Loading
import com.torn.efficient.ui.Formatting
import com.torn.efficient.ui.rememberClock
import com.torn.efficient.ui.components.KeyValueRow
import com.torn.efficient.ui.components.SectionCard
import com.torn.efficient.ui.components.StatBar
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Status",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            if (state is Ready && (state as Ready).refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )
            }
        }

        when (val st = state) {
            is NotSignedIn -> {
                Text("Sign in with your Torn API key to see your status.", style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onGoToAccount) { Text("Open Account") }
            }

            is Loading -> {
                Text("Loading…", style = MaterialTheme.typography.bodyLarge)
            }

            is Ready -> {
                if (st.status == null) {
                    Text("No data yet. Pull down or wait for the first sync.", style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = { vm.refresh() }) { Text("Refresh") }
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

    SectionCard(title = "Bars") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StatBar("Energy", status.energy, status.maxEnergy, EnergyColor, trailing = energyCountdown(st, now))
            StatBar("Nerve", status.nerve, status.maxNerve, NerveColor, trailing = nerveCountdown(st, now))
            StatBar("Health", status.health, 100, HealthColor)
            StatBar("Happy", status.happy, 100, HappyColor)
        }
    }

    if (st.detention != null) {
        SectionCard(
            title = if (st.detention.kind == DetentionKind.HOSPITAL) "In hospital" else "In jail",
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
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }

    SectionCard(title = "Account") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyValueRow("Name", status.name)
            KeyValueRow("Level", Formatting.number(status.level))
            status.rank?.let { KeyValueRow("Rank", it) }
            KeyValueRow("Money", Formatting.money(status.money))
            if (status.chain > 0) KeyValueRow("Chain", "x${status.chain}")
        }
    }

    status.job?.let { job ->
        SectionCard(title = "Job") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                job.name?.let { KeyValueRow("Current", it) }
                job.remainingSeconds?.let { remaining ->
                    val ms = remaining * 1000L
                    val done = ms <= 0
                    KeyValueRow(
                        "Finishes",
                        if (done) "Ready now" else (Formatting.countdownFrom(
                            (now / 1000) + remaining, now,
                        ) ?: "soon"),
                    )
                }
            }
        }
    }

    status.travel?.let { travel ->
        val arriving = travel.arrived != null && travel.arrived * 1000L > now
        SectionCard(title = "Travel") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                travel.destination?.let { KeyValueRow("Destination", it) }
                if (arriving) {
                    KeyValueRow("Arrives", Formatting.countdownFrom(travel.arrived, now) ?: "any moment")
                } else {
                    KeyValueRow("Status", "In Torn")
                }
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
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

private fun hasActiveCountdown(st: Ready): Boolean {
    val s = st.status ?: return false
    return (s.energy < s.maxEnergy) || (s.nerve < s.maxNerve) ||
        (s.job?.remainingSeconds ?: 0L) > 0L ||
        (s.travel?.arrived ?: 0L) > 0L
}

@Composable
private fun energyCountdown(st: Ready, now: Long): String? {
    val s = st.status ?: return null
    if (s.energy >= s.maxEnergy) return "full"
    val missing = s.maxEnergy - s.energy
    val seconds = missing.toLong() * GameRules.ENERGY_REGEN_SECONDS
    return Formatting.countdownFrom((now / 1000) + seconds, now)
}

@Composable
private fun nerveCountdown(st: Ready, now: Long): String? {
    val s = st.status ?: return null
    if (s.nerve >= s.maxNerve) return "full"
    val missing = s.maxNerve - s.nerve
    val seconds = missing.toLong() * GameRules.NERVE_REGEN_SECONDS
    return Formatting.countdownFrom((now / 1000) + seconds, now)
}

@Composable
private fun rememberViewModel(container: ServiceContainer) =
    viewModel {
        StatusViewModel(container)
    }