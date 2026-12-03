package com.stillshelf.app.ui.components

import com.stillshelf.app.ui.theme.ThemedAlertDialog as AlertDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stillshelf.app.ui.theme.LocalAppThemeDefinition
import com.stillshelf.app.ui.theme.liveFrostAvailable

data class ActionConfirmation(val title: String, val message: String, val confirmLabel: String) {
    companion object {
        val ListeningProgress = ActionConfirmation("Change listening progress?",
            "This changes the saved finished or played status and may change the playback position.", "Continue")
        val ResetProgress = ActionConfirmation("Reset progress?",
            "This will set the episode back to 0% and stop playback if it is playing.", "Reset")
        val RemoveDownload = ActionConfirmation("Remove download?",
            "This removes the downloaded files from this device. You will need a connection to stream or download them again.", "Remove")
        val RemoveFromList = ActionConfirmation("Remove from this list?",
            "This removes the item from this list. It does not delete it from your library.", "Remove")
        val RemoveFromContinueListening = ActionConfirmation("Remove from Continue Listening?",
            "Removing this book resets its saved progress to 0% and syncs the reset to your Audiobookshelf server. The book stays in your library.",
            "Reset and remove")
        val ClearSearch = ActionConfirmation("Clear recent searches?",
            "This removes your saved recent searches.", "Clear")
    }
}

/** Keep the selected action until confirmation; a changed target cancels the request. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberConfirmedAction(
    confirmation: ActionConfirmation?,
    targetKey: Any? = Unit,
    onConfirmed: () -> Unit,
    frostArtworkUrl: String? = null
): () -> Unit {
    var pending by remember(targetKey) { mutableStateOf<Pair<ActionConfirmation, () -> Unit>?>(null) }
    pending?.let { (details, action) ->
        val confirm = {
            if (pending != null) {
                pending = null
                action()
            }
        }
        if (liveFrostAvailable(true)) {
            BasicAlertDialog(onDismissRequest = { pending = null }) {
                FrostedPopupSurface(
                    artworkUrl = frostArtworkUrl,
                    modifier = Modifier,
                    shape = LocalAppThemeDefinition.current.geometry.dialog,
                    captureEnabled = true
                ) { ink ->
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(details.title, color = ink, style = MaterialTheme.typography.headlineSmall)
                        Text(details.message, color = ink, style = MaterialTheme.typography.bodyMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { pending = null }) { Text("Cancel", color = ink) }
                            TextButton(onClick = confirm) { Text(details.confirmLabel, color = ink) }
                        }
                    }
                }
            }
        } else {
            AlertDialog(
                onDismissRequest = { pending = null },
                title = { Text(details.title) },
                text = { Text(details.message) },
                confirmButton = { TextButton(onClick = confirm) { Text(details.confirmLabel) } },
                dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } }
            )
        }
    }
    return {
        if (confirmation == null) onConfirmed()
        else pending = confirmation to onConfirmed
    }
}
