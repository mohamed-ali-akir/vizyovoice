package dev.vizyovoice.hub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import dev.vizyovoice.contracts.Api
import dev.vizyovoice.domain.port.inbound.GetStatus
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import dev.vizyovoice.hub.R
import kotlinx.coroutines.delay

@Composable
internal fun HomeScreen(
    status: GetStatus,
    feedback: ObserveFeedback,
    overlayAllowed: Boolean,
    onNavigate: (Screen) -> Unit,
) {
    var aiOnline by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focus.requestFocus()
        while (true) {
            aiOnline = status().aiOnline
            delay(STATUS_REFRESH_MILLIS)
        }
    }
    LaunchedEffect(Unit) { feedback.feedback.collect { last = it.message } }
    val address = LocalAddress.ipv4()

    Column(
        modifier = Modifier.fillMaxSize().background(HubColors.Background).padding(48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.home_title), style = MaterialTheme.typography.displayMedium, color = Color.White)
        Text(stringResource(R.string.home_subtitle), style = MaterialTheme.typography.titleLarge, color = HubColors.Soft)
        Text(
            if (address !=
                null
            ) {
                stringResource(R.string.home_address, "$address:${Api.DEFAULT_PORT}")
            } else {
                stringResource(R.string.home_no_network)
            },
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(14.dp).background(if (aiOnline) HubColors.Ok else HubColors.Warn, CircleShape))
            Spacer(Modifier.size(12.dp))
            Text(
                stringResource(if (aiOnline) R.string.home_ai_online else R.string.home_ai_offline),
                style = MaterialTheme.typography.titleMedium,
                color = if (aiOnline) HubColors.Ok else HubColors.Warn,
            )
        }
        last?.let {
            Text(
                stringResource(R.string.home_last_feedback, it),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
        }
        if (!overlayAllowed) {
            Text(stringResource(R.string.home_overlay_missing), style = MaterialTheme.typography.bodyMedium, color = HubColors.Error)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Button(onClick = { onNavigate(Screen.PAIRING) }, modifier = Modifier.focusRequester(focus)) {
                Text(stringResource(R.string.home_pair))
            }
            OutlinedButton(onClick = { onNavigate(Screen.SETTINGS) }) { Text(stringResource(R.string.home_settings)) }
        }
    }
}

private const val STATUS_REFRESH_MILLIS = 15_000L
