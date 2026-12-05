package dev.vizyovoice.remote.ui.remote

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.ui.ErrorBanner
import dev.vizyovoice.remote.ui.speechErrorMessage

private enum class MicPermission { Unknown, Denied, PermanentlyDenied }

/** Main screen: microphone, quick buttons, feedback of the projector. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(
    viewModel: RemoteViewModel,
    simple: Boolean,
    onOpenMacros: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRoutines: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val mic = rememberMic(viewModel, listening = state.listening)

    // Status polling and event stream only while this screen is visible.
    LifecycleStartEffect(viewModel) {
        viewModel.onVisible()
        onStopOrDispose { viewModel.onHidden() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    AiStatusChip(state.aiOnline)
                    if (!simple) {
                        IconButton(onClick = onOpenMacros) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = stringResource(R.string.macros_title))
                        }
                        IconButton(onClick = onOpenRoutines) {
                            Icon(Icons.Filled.Alarm, contentDescription = stringResource(R.string.routines_title))
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            state.error?.let { error ->
                ErrorBanner(
                    error = error,
                    onRetry = if (state.canRetry) viewModel::retry else null,
                    onDismiss = viewModel::dismissError,
                )
            }

            if (mic.available) {
                MicButton(listening = state.listening, onClick = mic.onClick, large = simple)
                Text(
                    stringResource(if (state.listening) R.string.mic_listening else R.string.mic_hint),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (state.partialTranscript.isNotBlank()) {
                Text(
                    state.partialTranscript,
                    style = MaterialTheme.typography.titleMedium,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                )
            }
            PermissionMessage(mic.permission, onOpenSettings = { context.startActivity(appSettingsIntent(context.packageName)) })

            if (!mic.available || mic.permission == MicPermission.PermanentlyDenied) {
                TypedSentence(
                    text = state.typedText,
                    unavailableMessage = !mic.available,
                    onTextChange = viewModel::onTypedTextChange,
                    onSend = viewModel::sendTypedText,
                )
            }

            if (state.sending) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            FeedbackCard(state, large = simple)
            if (simple) BigButtons(onCommand = viewModel::sendCommand) else QuickActions(onAction = viewModel::sendQuickAction)
        }
    }
}

/** What the screen needs from the microphone: availability, permission state, click action. */
private class MicHandle(
    val available: Boolean,
    val permission: MicPermission,
    val onClick: () -> Unit,
)

/** Speech recognizer + RECORD_AUDIO permission, requested on first use. */
@Composable
private fun rememberMic(
    viewModel: RemoteViewModel,
    listening: Boolean,
): MicHandle {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val recognitionAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    var permission by rememberSaveable { mutableStateOf(MicPermission.Unknown) }

    val speech =
        remember(context, viewModel) {
            if (!recognitionAvailable) {
                null
            } else {
                SpeechController(
                    context,
                    object : SpeechCallbacks {
                        override fun onListeningChanged(listening: Boolean) = viewModel.onListeningChanged(listening)

                        override fun onPartial(text: String) = viewModel.onPartialResult(text)

                        override fun onFinal(text: String) = viewModel.onFinalResult(text)

                        override fun onError(code: Int) = viewModel.onSpeechError(speechErrorMessage(code))
                    },
                )
            }
        }
    DisposableEffect(speech) { onDispose { speech?.destroy() } }

    // Never keep listening in the background.
    LifecycleStartEffect(speech) { onStopOrDispose { speech?.stop() } }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permission =
                when {
                    granted -> {
                        MicPermission.Unknown
                    }

                    activity != null &&
                        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO) -> {
                        MicPermission.Denied
                    }

                    else -> {
                        MicPermission.PermanentlyDenied
                    }
                }
            if (granted) speech?.start()
        }

    val onMicClick: () -> Unit = onClick@{
        when {
            speech == null -> {
                return@onClick
            }

            listening -> {
                speech.stop()
            }

            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> {
                permission = MicPermission.Unknown
                speech.start()
            }

            else -> {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    return MicHandle(available = speech != null, permission = permission, onClick = onMicClick)
}

@Composable
private fun AiStatusChip(aiOnline: Boolean?) {
    val (label, color) =
        when (aiOnline) {
            true -> stringResource(R.string.ai_online) to Color(0xFF2E7D32)
            false -> stringResource(R.string.ai_offline) to Color(0xFFEF6C00)
            null -> stringResource(R.string.ai_unknown) to MaterialTheme.colorScheme.outline
        }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun MicButton(
    listening: Boolean,
    onClick: () -> Unit,
    large: Boolean,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(if (large) 200.dp else 144.dp),
        shape = CircleShape,
        colors =
            if (listening) {
                IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.error)
            } else {
                IconButtonDefaults.filledIconButtonColors()
            },
    ) {
        Icon(
            imageVector = if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
            contentDescription = stringResource(if (listening) R.string.mic_stop else R.string.mic_start),
            modifier = Modifier.size(if (large) 96.dp else 64.dp),
        )
    }
}

@Composable
private fun PermissionMessage(
    permission: MicPermission,
    onOpenSettings: () -> Unit,
) {
    if (permission == MicPermission.Unknown) return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.mic_permission_denied), style = MaterialTheme.typography.bodyMedium)
            if (permission == MicPermission.PermanentlyDenied) {
                Text(stringResource(R.string.mic_permission_permanent), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.action_open_settings)) }
            }
        }
    }
}

@Composable
private fun TypedSentence(
    text: String,
    unavailableMessage: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    if (unavailableMessage) {
        Text(stringResource(R.string.speech_unavailable), style = MaterialTheme.typography.bodyMedium)
    }
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.typed_label)) },
        placeholder = { Text(stringResource(R.string.typed_placeholder)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { onSend() }),
        trailingIcon = {
            IconButton(onClick = onSend, enabled = text.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.action_send))
            }
        },
    )
}

@Composable
private fun FeedbackCard(
    state: RemoteUiState,
    large: Boolean,
) {
    val feedback = state.feedback
    if (state.lastUtterance == null && feedback == null) return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val heard = feedback?.utterance ?: state.lastUtterance
            if (heard != null) {
                Text(stringResource(R.string.last_utterance, heard), style = MaterialTheme.typography.bodyMedium)
            }
            if (feedback != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (feedback.success) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                        contentDescription =
                            stringResource(if (feedback.success) R.string.feedback_success else R.string.feedback_failure),
                        tint = if (feedback.success) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                    )
                    Text(
                        feedback.message,
                        style = if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (feedback.offline) {
                    AssistChip(
                        onClick = {},
                        label = { Text(stringResource(R.string.feedback_offline)) },
                        leadingIcon = { Icon(Icons.Filled.CloudOff, contentDescription = null) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActions(onAction: (QuickAction) -> Unit) {
    val rows =
        listOf(
            listOf(QuickAction.VolumeDown, QuickAction.VolumeUp, QuickAction.Pause),
            listOf(QuickAction.Play, QuickAction.YouTube, QuickAction.Netflix),
        )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { action ->
                    val (icon, label) = action.appearance()
                    FilledTonalButton(onClick = { onAction(action) }, modifier = Modifier.weight(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(icon, contentDescription = null)
                            Text(stringResource(label), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private fun QuickAction.appearance(): Pair<ImageVector, Int> =
    when (this) {
        QuickAction.VolumeDown -> Icons.AutoMirrored.Filled.VolumeDown to R.string.quick_volume_down
        QuickAction.VolumeUp -> Icons.AutoMirrored.Filled.VolumeUp to R.string.quick_volume_up
        QuickAction.Pause -> Icons.Filled.Pause to R.string.quick_pause
        QuickAction.Play -> Icons.Filled.PlayArrow to R.string.quick_play
        QuickAction.YouTube -> Icons.Filled.SmartDisplay to R.string.app_youtube
        QuickAction.Netflix -> Icons.Filled.Movie to R.string.app_netflix
    }

private fun appSettingsIntent(packageName: String): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
