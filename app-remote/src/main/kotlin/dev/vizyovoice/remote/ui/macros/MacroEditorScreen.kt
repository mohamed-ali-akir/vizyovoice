package dev.vizyovoice.remote.ui.macros

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.MediaActionDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.ui.ErrorBanner
import dev.vizyovoice.remote.ui.asString
import dev.vizyovoice.remote.ui.describe
import dev.vizyovoice.remote.ui.label
import dev.vizyovoice.remote.ui.labelRes
import dev.vizyovoice.remote.ui.remote.QUICK_VOLUME_STEP
import kotlin.math.roundToInt

private const val MAX_VOLUME = 100f
private const val VOLUME_SLIDER_STEPS = 19
private const val DEFAULT_VOLUME = 40f
private const val MAX_MINUTES = 240
private const val MAX_MESSAGE_LENGTH = 200

/** Macro creation: a name, then commands picked from a palette. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacroEditorScreen(
    editor: MacroEditorState,
    viewModel: MacrosViewModel,
) {
    BackHandler(onBack = viewModel::closeEditor)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.macro_editor_title)) },
                navigationIcon = {
                    IconButton(onClick = viewModel::closeEditor) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::save, enabled = !editor.saving) { Text(stringResource(R.string.action_save)) }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = editor.name,
                onValueChange = viewModel::onNameChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.macro_name_label)) },
                placeholder = { Text(stringResource(R.string.macro_name_placeholder)) },
            )
            editor.error?.let { ErrorBanner(error = it) }

            Text(
                stringResource(R.string.macro_commands_title, editor.commands.size, MAX_COMMANDS_PER_MACRO),
                style = MaterialTheme.typography.titleMedium,
            )
            if (editor.commands.isEmpty()) {
                Text(stringResource(R.string.macro_commands_empty), style = MaterialTheme.typography.bodyMedium)
            }
            editor.commands.forEachIndexed { index, command ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1}. ${command.describe().asString()}", modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.removeCommand(index) }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.macro_remove_command))
                    }
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.macro_palette_title), style = MaterialTheme.typography.titleMedium)
            if (!editor.canAddCommand) {
                Text(stringResource(R.string.macro_commands_full, MAX_COMMANDS_PER_MACRO), style = MaterialTheme.typography.bodySmall)
            }
            CommandPalette(enabled = editor.canAddCommand && !editor.saving, onAdd = viewModel::addCommand)
            Button(onClick = viewModel::save, enabled = !editor.saving, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommandPalette(
    enabled: Boolean,
    onAdd: (CommandDto) -> Unit,
) {
    var volume by rememberSaveable { mutableFloatStateOf(DEFAULT_VOLUME) }
    var minutes by rememberSaveable { mutableStateOf("30") }
    var message by rememberSaveable { mutableStateOf("") }

    // Absolute volume
    Text(stringResource(R.string.palette_volume, volume.roundToInt()), style = MaterialTheme.typography.labelLarge)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Slider(
            value = volume,
            onValueChange = { volume = it },
            valueRange = 0f..MAX_VOLUME,
            steps = VOLUME_SLIDER_STEPS,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = { onAdd(CommandDto.SetVolume(volume.roundToInt())) }, enabled = enabled) {
            Text(stringResource(R.string.action_add))
        }
    }

    // Relative volume
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PaletteChip(CommandDto.AdjustVolume(-QUICK_VOLUME_STEP), enabled, onAdd)
        PaletteChip(CommandDto.AdjustVolume(QUICK_VOLUME_STEP), enabled, onAdd)
    }

    // Applications
    Text(stringResource(R.string.palette_apps), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppDto.entries.forEach { app ->
            AssistChip(onClick = { onAdd(CommandDto.LaunchApp(app)) }, enabled = enabled, label = { Text(app.label().asString()) })
        }
    }

    // Media
    Text(stringResource(R.string.palette_media), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MediaActionDto.entries.forEach { action ->
            AssistChip(
                onClick = { onAdd(CommandDto.Media(action)) },
                enabled = enabled,
                label = { Text(stringResource(action.labelRes())) },
            )
        }
    }

    // Sleep timer
    val minutesValue = minutes.toIntOrNull()?.takeIf { it in 1..MAX_MINUTES }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = minutes,
            onValueChange = { text -> minutes = text.filter(Char::isDigit).take(3) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            label = { Text(stringResource(R.string.palette_timer_label)) },
            isError = minutes.isNotEmpty() && minutesValue == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        OutlinedButton(onClick = { minutesValue?.let { onAdd(CommandDto.SleepTimer(it)) } }, enabled = enabled && minutesValue != null) {
            Text(stringResource(R.string.action_add))
        }
    }

    // Message on the projector
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = message,
            onValueChange = { message = it.take(MAX_MESSAGE_LENGTH) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            label = { Text(stringResource(R.string.palette_message_label)) },
        )
        OutlinedButton(
            onClick = {
                onAdd(CommandDto.ShowMessage(message.trim()))
                message = ""
            },
            enabled = enabled && message.isNotBlank(),
        ) {
            Text(stringResource(R.string.action_add))
        }
    }
}

@Composable
private fun PaletteChip(
    command: CommandDto,
    enabled: Boolean,
    onAdd: (CommandDto) -> Unit,
) {
    AssistChip(onClick = { onAdd(command) }, enabled = enabled, label = { Text(command.describe().asString()) })
}
