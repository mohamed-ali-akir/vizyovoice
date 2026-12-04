package dev.vizyovoice.remote.ui.pairing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.DiscoveredProjector
import dev.vizyovoice.remote.ui.ErrorBanner
import dev.vizyovoice.remote.ui.UiText
import dev.vizyovoice.remote.ui.asString

/** First launch: find the projector (mDNS or manual address), then type the PIN it shows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PairingScreen(
    viewModel: PairingViewModel,
    notice: UiText?,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleStartEffect(viewModel) {
        viewModel.startDiscovery()
        onStopOrDispose { viewModel.stopDiscovery() }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.pairing_title)) }) }) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (notice != null) ErrorBanner(error = notice)
            when (state.step) {
                PairingStep.ChooseProjector -> ChooseProjector(state, viewModel)
                PairingStep.EnterPin -> EnterPin(state, viewModel)
            }
        }
    }
}

@Composable
private fun ChooseProjector(
    state: PairingUiState,
    viewModel: PairingViewModel,
) {
    Text(stringResource(R.string.pairing_choose_intro), style = MaterialTheme.typography.bodyLarge)

    if (state.searching) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.pairing_searching), style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (state.discoveryFailed) {
        Text(
            stringResource(R.string.pairing_discovery_failed),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    state.discovered.forEach { projector -> ProjectorCard(projector, onClick = { viewModel.select(projector) }) }

    HorizontalDivider()
    Text(stringResource(R.string.pairing_manual_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.pairing_manual_hint), style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
        value = state.manualAddress,
        onValueChange = viewModel::onManualAddressChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.pairing_manual_label)) },
        placeholder = { Text(stringResource(R.string.pairing_manual_placeholder)) },
        isError = state.manualAddressInvalid,
        supportingText =
            if (state.manualAddressInvalid) {
                { Text(stringResource(R.string.pairing_manual_invalid)) }
            } else {
                null
            },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { viewModel.confirmManualAddress() }),
    )
    OutlinedButton(
        onClick = viewModel::confirmManualAddress,
        enabled = state.manualAddress.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.action_continue))
    }
}

@Composable
private fun ProjectorCard(
    projector: DiscoveredProjector,
    onClick: () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Filled.Videocam, contentDescription = null)
            Column {
                Text(projector.name, style = MaterialTheme.typography.titleMedium)
                Text(projector.address.toString(), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun EnterPin(
    state: PairingUiState,
    viewModel: PairingViewModel,
) {
    Text(
        stringResource(R.string.pairing_pin_intro, state.selected?.toString().orEmpty()),
        style = MaterialTheme.typography.bodyLarge,
    )
    OutlinedTextField(
        value = state.pin,
        onValueChange = viewModel::onPinChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.pairing_pin_label)) },
        textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center, letterSpacing = 8.sp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { viewModel.pair() }),
        enabled = !state.inProgress,
    )
    state.error?.let { ErrorBanner(error = it) }
    Button(onClick = viewModel::pair, enabled = state.canPair, modifier = Modifier.fillMaxWidth()) {
        if (state.inProgress) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            Text(stringResource(R.string.pairing_pin_action))
        }
    }
    TextButton(onClick = viewModel::backToProjectors, enabled = !state.inProgress, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.pairing_change_projector))
    }
}
