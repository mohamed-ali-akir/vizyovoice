package dev.vizyovoice.hub.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import dev.vizyovoice.adapters.ollama.OllamaInterpreter
import dev.vizyovoice.adapters.storage.HubSettings
import dev.vizyovoice.adapters.storage.SettingsStore
import dev.vizyovoice.hub.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Ollama URL and model, and the Mawaqit mosque, stored in DataStore; adapters read them on every call. */
@Composable
internal fun SettingsScreen(
    store: SettingsStore,
    ollama: OllamaInterpreter,
    onBack: () -> Unit,
) {
    var url by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var mosque by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<Pair<Int, Color>?>(null) }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) {
        val current = store.settings.first()
        url = current.ollamaUrl
        model = current.model
        mosque = current.mawaqitSlug
        voice = current.voiceUrl
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)

    Column(
        modifier = Modifier.fillMaxSize().background(HubColors.Background).padding(48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineLarge, color = Color.White)
        OutlinedTextField(
            value = url,
            onValueChange = { url = it.trim() },
            label = { androidx.compose.material3.Text(stringResource(R.string.settings_url)) },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.width(560.dp),
        )
        OutlinedTextField(
            value = model,
            onValueChange = { model = it.trim() },
            label = { androidx.compose.material3.Text(stringResource(R.string.settings_model)) },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.width(560.dp),
        )
        OutlinedTextField(
            value = mosque,
            onValueChange = { mosque = MosqueId.clean(it) },
            label = { androidx.compose.material3.Text(stringResource(R.string.settings_mosque)) },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.width(560.dp),
        )
        OutlinedTextField(
            value = voice,
            onValueChange = { voice = it.trim() },
            label = { androidx.compose.material3.Text(stringResource(R.string.settings_voice)) },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.width(560.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            // Saves a valid address, then runs [check] (warm-up or probe) and shows its result.
            fun saveThen(check: suspend () -> Boolean) {
                val normalized = OllamaUrl.normalize(url)
                // A blank voice address turns speech off; anything else must be a valid address too.
                val voiceUrl = if (voice.isBlank()) "" else OllamaUrl.normalize(voice)
                if (normalized == null || voiceUrl == null) {
                    message = R.string.settings_invalid_url to HubColors.Error
                    return
                }
                url = normalized
                voice = voiceUrl
                scope.launch {
                    val current = store.settings.first()
                    val slug = mosque.ifBlank { HubSettings.DEFAULT_MAWAQIT_SLUG }
                    store.saveSettings(
                        current.copy(ollamaUrl = normalized, model = model.trim(), mawaqitSlug = slug, voiceUrl = voiceUrl),
                    )
                    message = R.string.settings_saved to HubColors.Soft
                    message = if (check()) R.string.settings_online to HubColors.Ok else R.string.settings_offline to HubColors.Error
                }
            }
            Button(onClick = { saveThen { ollama.warmUp() } }) { Text(stringResource(R.string.settings_save)) }
            OutlinedButton(onClick = { saveThen { ollama.isOnline() } }) { Text(stringResource(R.string.settings_test)) }
            OutlinedButton(onClick = onBack) { Text(stringResource(R.string.back)) }
        }
        message?.let { (text, color) -> Text(stringResource(text), style = MaterialTheme.typography.titleMedium, color = color) }
    }
}
