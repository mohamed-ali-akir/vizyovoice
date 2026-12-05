package dev.vizyovoice.remote.ui.remote

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.InfoTopicDto
import dev.vizyovoice.contracts.MediaActionDto
import dev.vizyovoice.remote.R

/** The six buttons of the simplified remote ("Télécommande Papa"): direct commands, no AI involved. */
enum class BigAction(
    val command: CommandDto,
    val icon: ImageVector,
    @param:StringRes val label: Int,
) {
    Pause(CommandDto.Media(MediaActionDto.PAUSE), Icons.Filled.Pause, R.string.big_pause),
    Play(CommandDto.Media(MediaActionDto.PLAY), Icons.Filled.PlayArrow, R.string.big_play),
    VolumeDown(CommandDto.AdjustVolume(-QUICK_VOLUME_STEP), Icons.AutoMirrored.Filled.VolumeDown, R.string.big_volume_down),
    VolumeUp(CommandDto.AdjustVolume(QUICK_VOLUME_STEP), Icons.AutoMirrored.Filled.VolumeUp, R.string.big_volume_up),
    YouTube(CommandDto.LaunchApp(AppDto.YOUTUBE), Icons.Filled.SmartDisplay, R.string.big_youtube),
    Prayer(CommandDto.Tell(InfoTopicDto.NEXT_PRAYER), Icons.Filled.AccessTime, R.string.big_prayer),
}

@Composable
internal fun BigButtons(onCommand: (CommandDto) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        BigAction.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { action ->
                    FilledTonalButton(
                        onClick = { onCommand(action.command) },
                        modifier = Modifier.weight(1f).height(112.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(action.icon, contentDescription = null, modifier = Modifier.size(40.dp))
                            Text(stringResource(action.label), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
