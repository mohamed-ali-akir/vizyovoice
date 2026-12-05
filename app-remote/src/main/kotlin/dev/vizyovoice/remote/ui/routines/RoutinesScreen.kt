package dev.vizyovoice.remote.ui.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vizyovoice.contracts.KidModeDto
import dev.vizyovoice.contracts.RoutineDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.ui.ErrorBanner
import dev.vizyovoice.remote.ui.asString
import dev.vizyovoice.remote.ui.describe
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** Routines run by the projector at a fixed time: spoken reminders and planned macros. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesScreen(
    viewModel: RoutinesViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.routines_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = viewModel::openEditor,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.routines_new)) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // Room under the last card so the "Programmer" button never hides it.
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.error?.let { error ->
                item { ErrorBanner(error = error, onRetry = viewModel::refresh, onDismiss = viewModel::dismissError) }
            }
            if (state.loading) {
                item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            } else if (state.routines.isEmpty() && state.error == null) {
                item { Text(stringResource(R.string.routines_empty), style = MaterialTheme.typography.bodyMedium) }
            }
            items(state.routines, key = { it.name }) { routine ->
                RoutineCard(routine, onDelete = { viewModel.delete(routine.name) })
            }
            state.kidMode?.let { kidMode ->
                item(key = "kid-mode") { KidModeCard(kidMode, viewModel::changeKidMode) }
            }
            if (state.alerts.isNotEmpty()) {
                item(key = "prayer-alerts") { PrayerAlertsCard(state.alerts, viewModel::setAlert) }
            }
        }
    }

    state.editor?.let { RoutineEditor(it, state.macros, viewModel) }
}

@Composable
private fun RoutineCard(
    routine: RoutineDto,
    onDelete: () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${clockText(routine.minuteOfDay)} · ${daysText(routine)}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(routine.commands.map { it.describe().asString() }.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.routines_delete))
            }
        }
    }
}

/** Kid mode: on or off, minutes of video a day, and the YouTube channels allowed (none = all). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KidModeCard(
    mode: KidModeDto,
    onChange: (KidModeDto.() -> KidModeDto) -> Unit,
) {
    var channel by rememberSaveable { mutableStateOf("") }
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.kid_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(checked = mode.enabled, onCheckedChange = { on -> onChange { copy(enabled = on) } })
            }
            Text(stringResource(R.string.kid_hint), style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onChange { copy(dailyMinutes = (dailyMinutes - STEP_MINUTES).coerceAtLeast(MIN_MINUTES)) } }) {
                    Text("−$STEP_MINUTES")
                }
                Text(
                    stringResource(R.string.kid_minutes, mode.usedToday, mode.dailyMinutes),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { onChange { copy(dailyMinutes = (dailyMinutes + STEP_MINUTES).coerceAtMost(MAX_MINUTES)) } }) {
                    Text("+$STEP_MINUTES")
                }
            }
            Text(stringResource(R.string.kid_channels), style = MaterialTheme.typography.labelLarge)
            if (mode.channels.isEmpty()) Text(stringResource(R.string.kid_channels_all), style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                mode.channels.forEach { name ->
                    InputChip(
                        selected = false,
                        onClick = { onChange { copy(channels = channels - name) } },
                        label = { Text(name) },
                        trailingIcon = { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.kid_channel_remove, name)) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = channel,
                    onValueChange = { channel = it },
                    label = { Text(stringResource(R.string.kid_channel_add_label)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    enabled = channel.isNotBlank(),
                    onClick = {
                        val added = channel.trim()
                        onChange { copy(channels = channels + added) }
                        channel = ""
                    },
                ) { Text(stringResource(R.string.kid_channel_add)) }
            }
        }
    }
}

private const val STEP_MINUTES = 15
private const val MIN_MINUTES = 15
private const val MAX_MINUTES = 600

/** One row per prayer: off, discreet (silent bubble) or full (pause, full screen, spoken). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrayerAlertsCard(
    alerts: Map<String, String>,
    onChange: (prayer: String, mode: String) -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.alerts_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.alerts_hint), style = MaterialTheme.typography.bodySmall)
            PRAYERS.filter { (key, _) -> key in alerts }.forEach { (key, label) ->
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MODES.forEach { (mode, modeLabel) ->
                        FilterChip(
                            selected = alerts[key] == mode,
                            onClick = { onChange(key, mode) },
                            label = { Text(stringResource(modeLabel)) },
                        )
                    }
                }
            }
        }
    }
}

private val PRAYERS =
    listOf(
        "FAJR" to R.string.prayer_fajr,
        "SHURUQ" to R.string.prayer_shuruq,
        "DHUHR" to R.string.prayer_dhuhr,
        "ASR" to R.string.prayer_asr,
        "MAGHRIB" to R.string.prayer_maghrib,
        "ISHA" to R.string.prayer_isha,
    )
private val MODES = listOf("OFF" to R.string.alert_off, "DISCREET" to R.string.alert_discreet, "FULL" to R.string.alert_full)

@Composable
private fun daysText(routine: RoutineDto): String =
    when {
        routine.once -> stringResource(R.string.routines_once)
        routine.days.isEmpty() -> stringResource(R.string.routines_every_day)
        else -> routine.days.mapNotNull { name -> DayOfWeek.entries.firstOrNull { it.name == name }?.let(::shortDay) }.joinToString(", ")
    }

private fun shortDay(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, Locale.FRENCH)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RoutineEditor(
    editor: RoutineEditorState,
    macros: List<String>,
    viewModel: RoutinesViewModel,
) {
    val time = rememberTimePickerState(editor.minuteOfDay / 60, editor.minuteOfDay % 60, is24Hour = true)
    LaunchedEffect(time) {
        snapshotFlow { time.hour * 60 + time.minute }.collect { minute -> viewModel.edit { copy(minuteOfDay = minute) } }
    }
    AlertDialog(
        onDismissRequest = viewModel::closeEditor,
        title = { Text(stringResource(R.string.routines_new)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    RoutineKind.entries.forEachIndexed { index, kind ->
                        SegmentedButton(
                            selected = editor.kind == kind,
                            onClick = { viewModel.edit { copy(kind = kind) } },
                            shape = SegmentedButtonDefaults.itemShape(index, RoutineKind.entries.size),
                        ) {
                            Text(
                                stringResource(
                                    if (kind ==
                                        RoutineKind.MESSAGE
                                    ) {
                                        R.string.routines_kind_message
                                    } else {
                                        R.string.routines_kind_macro
                                    },
                                ),
                            )
                        }
                    }
                }
                if (editor.kind == RoutineKind.MESSAGE) {
                    OutlinedTextField(
                        value = editor.message,
                        onValueChange = { text -> viewModel.edit { copy(message = text.take(MAX_MESSAGE)) } },
                        label = { Text(stringResource(R.string.routines_message)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (macros.isEmpty()) {
                    Text(stringResource(R.string.routines_no_macro), style = MaterialTheme.typography.bodyMedium)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        macros.forEach { name ->
                            FilterChip(
                                selected = editor.macro == name,
                                onClick = { viewModel.edit { copy(macro = name) } },
                                label = { Text(name) },
                            )
                        }
                    }
                }
                TimeInput(state = time)
                Text(stringResource(R.string.routines_days_hint), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(selected = day in editor.days, onClick = { viewModel.toggleDay(day) }, label = { Text(shortDay(day)) })
                    }
                }
                editor.error?.let { ErrorBanner(it) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::save, enabled = !editor.saving) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = viewModel::closeEditor) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private const val MAX_MESSAGE = 200
