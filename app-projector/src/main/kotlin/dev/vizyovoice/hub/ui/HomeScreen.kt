package dev.vizyovoice.hub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import dev.vizyovoice.domain.model.DailyVerse
import dev.vizyovoice.domain.model.HomeDay
import dev.vizyovoice.domain.model.Weather
import dev.vizyovoice.domain.port.inbound.GetStatus
import dev.vizyovoice.domain.port.inbound.HomeBoard
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import dev.vizyovoice.hub.R
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * The projector's home: what the family sees when nothing plays. Clock, dates, next prayer, weather and a verse
 * fill the screen; the hub's state (address, local AI, last action) and its two buttons stay small at the bottom.
 */
@Composable
internal fun HomeScreen(
    status: GetStatus,
    feedback: ObserveFeedback,
    board: HomeBoard,
    overlayAllowed: Boolean,
    onNavigate: (Screen) -> Unit,
) {
    var aiOnline by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf<String?>(null) }
    var time by remember { mutableStateOf(clock()) }
    var day by remember { mutableStateOf<HomeDay?>(null) }
    var weather by remember { mutableStateOf<Weather?>(null) }
    var verse by remember { mutableStateOf<DailyVerse?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(Unit) { every(CLOCK_MILLIS) { time = clock() } }
    LaunchedEffect(Unit) { every(DAY_MILLIS) { day = board.day() } }
    LaunchedEffect(Unit) { every(WEATHER_MILLIS) { weather = board.weather() } }
    LaunchedEffect(Unit) { every(VERSE_MILLIS) { verse = board.verse() } }
    LaunchedEffect(Unit) { every(STATUS_MILLIS) { aiOnline = status().aiOnline } }
    LaunchedEffect(Unit) { feedback.feedback.collect { last = it.message } }

    Column(modifier = Modifier.fillMaxSize().background(HubColors.Background).padding(horizontal = 56.dp, vertical = 36.dp)) {
        HomeDashboard(time, day, weather, verse, Modifier.weight(1f))
        StatusLine(aiOnline, last, overlayAllowed)
        Row(modifier = Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Button(onClick = { onNavigate(Screen.PAIRING) }, modifier = Modifier.focusRequester(focus)) {
                Text(stringResource(R.string.home_pair))
            }
            OutlinedButton(onClick = { onNavigate(Screen.SETTINGS) }) { Text(stringResource(R.string.home_settings)) }
        }
    }
}

@Composable
private fun StatusLine(
    aiOnline: Boolean,
    last: String?,
    overlayAllowed: Boolean,
) {
    val address = LocalAddress.ipv4()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.size(12.dp).background(if (aiOnline) HubColors.Ok else HubColors.Warn, CircleShape))
        Text(
            stringResource(if (aiOnline) R.string.home_ai_online else R.string.home_ai_offline),
            style = MaterialTheme.typography.bodyLarge,
            color = if (aiOnline) HubColors.Ok else HubColors.Warn,
        )
        Text(
            if (address !=
                null
            ) {
                stringResource(R.string.home_address, "$address:${Api.DEFAULT_PORT}")
            } else {
                stringResource(R.string.home_no_network)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = HubColors.Soft,
        )
    }
    last?.let { Text(stringResource(R.string.home_last_feedback, it), style = MaterialTheme.typography.bodyLarge, color = Color.White) }
    if (!overlayAllowed) {
        Text(stringResource(R.string.home_overlay_missing), style = MaterialTheme.typography.bodyMedium, color = HubColors.Error)
    }
}

private val HOUR_MINUTE: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun clock(): String = LocalTime.now().format(HOUR_MINUTE)

/** Runs [refresh] now, then every [millis], until the screen leaves the composition. */
private suspend fun every(
    millis: Long,
    refresh: suspend () -> Unit,
) {
    while (true) {
        refresh()
        delay(millis)
    }
}

private const val CLOCK_MILLIS = 1_000L
private const val DAY_MILLIS = 30_000L
private const val WEATHER_MILLIS = 15 * 60_000L
private const val VERSE_MILLIS = 30 * 60_000L
private const val STATUS_MILLIS = 15_000L
