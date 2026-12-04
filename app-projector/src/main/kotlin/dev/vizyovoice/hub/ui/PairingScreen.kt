package dev.vizyovoice.hub.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import dev.vizyovoice.domain.model.PairingState
import dev.vizyovoice.domain.port.inbound.PairDevice
import dev.vizyovoice.hub.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shows a fresh PIN (projector-only: the phone can never start a pairing) and hides it once expired.
 * Leaving the screen withdraws the PIN; a burned PIN (too many wrong attempts) stays on this screen with a message.
 */
@Composable
internal fun PairingScreen(
    pairing: PairDevice,
    onBack: () -> Unit,
) {
    val state by pairing.state.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // Ignore whatever a previous visit left in the state until this screen has shown its own PIN.
    var started by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    BackHandler(onBack = onBack)
    DisposableEffect(pairing) { onDispose { pairing.cancelPairing() } }
    LaunchedEffect(Unit) {
        pairing.startPairing()
        started = true
        focus.requestFocus()
        while (true) {
            now = System.currentTimeMillis()
            delay(TICK_MILLIS)
        }
    }
    // Paired successfully: the PIN is consumed, go back home.
    LaunchedEffect(state, started) {
        if (started && state == PairingState.Paired) onBack()
    }
    val challenge = (state as? PairingState.Showing)?.challenge?.takeIf { started }
    val remaining = challenge?.let { ((it.expiresAtMillis - now) / MILLIS_PER_SECOND).toInt() } ?: 0

    Column(
        modifier = Modifier.fillMaxSize().background(HubColors.Background).padding(48.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.pair_title), style = MaterialTheme.typography.headlineLarge, color = Color.White)
        if (challenge != null && remaining > 0) {
            Text(
                challenge.pin.chunked(PIN_GROUP).joinToString(" "),
                style = TextStyle(fontSize = 96.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 8.sp),
                color = Color.White,
            )
            Text(stringResource(R.string.pair_hint), style = MaterialTheme.typography.titleLarge, color = HubColors.Soft)
            Text(stringResource(R.string.pair_remaining, remaining), style = MaterialTheme.typography.titleMedium, color = HubColors.Warn)
        } else {
            val reason = if (started && state == PairingState.Locked) R.string.pair_locked else R.string.pair_expired
            Text(stringResource(reason), style = MaterialTheme.typography.titleLarge, color = HubColors.Error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Button(onClick = { scope.launch { pairing.startPairing() } }, modifier = Modifier.focusRequester(focus)) {
                Text(stringResource(R.string.pair_new))
            }
            OutlinedButton(onClick = onBack) { Text(stringResource(R.string.back)) }
        }
    }
}

private const val TICK_MILLIS = 1_000L
private const val MILLIS_PER_SECOND = 1_000L
private const val PIN_GROUP = 3
