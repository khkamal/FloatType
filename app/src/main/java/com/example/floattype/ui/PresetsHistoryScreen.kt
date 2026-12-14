package com.example.floattype.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.floattype.model.KeywordHistoryEntry
import com.example.floattype.model.TypingPreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PresetsHistoryScreen(
  presets: List<TypingPreset>,
  history: List<KeywordHistoryEntry>,
  onSaveCurrentPreset: (String) -> Unit,
  onLoadPreset: (TypingPreset) -> Unit,
  onRenamePreset: (String, String) -> Unit,
  onDeletePreset: (String) -> Unit,
  onLoadHistory: (KeywordHistoryEntry) -> Unit,
  onDeleteHistoryEntry: (String) -> Unit,
  onClearHistory: () -> Unit,
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var newPresetName by remember { mutableStateOf("") }
  var renameTarget by remember { mutableStateOf<TypingPreset?>(null) }
  var renameInput by remember { mutableStateOf("") }
  var showClearHistoryConfirm by remember { mutableStateOf(false) }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Saved Presets Card
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Saved Presets",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
          FilledTonalButton(onClick = { showCreateDialog = true }) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Save Current")
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (presets.isEmpty()) {
          Text(
            text = "No presets saved yet. Configure your delays in Settings and tap Save Current.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { preset ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = preset.name,
                      style = MaterialTheme.typography.bodyLarge,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val s = preset.settings
                    Text(
                      text =
                        "${s.typingMode.displayName} • ${s.effectiveWordDelayMs}ms • ${s.afterKeywordAction.displayName}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  FilledTonalButton(onClick = { onLoadPreset(preset) }) {
                    Text("Load")
                  }
                  IconButton(
                    onClick = {
                      renameTarget = preset
                      renameInput = preset.name
                    }
                  ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Rename Preset")
                  }
                  IconButton(onClick = { onDeletePreset(preset.id) }) {
                    Icon(
                      Icons.Rounded.Delete,
                      contentDescription = "Delete Preset",
                      tint = MaterialTheme.colorScheme.error,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Keyword History Card
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.History,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Recent Keyword Lists",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
          if (history.isNotEmpty()) {
            TextButton(onClick = { showClearHistoryConfirm = true }) {
              Icon(
                Icons.Rounded.DeleteSweep,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Clear All")
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (history.isEmpty()) {
          Text(
            text = "Your recent keyword lists will appear here locally after you run a typing session.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            history.forEach { entry ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = entry.preview,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Medium,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${entry.keywordCount} keywords • ${formatter.format(Date(entry.timestampEpochMs))}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(onClick = { onLoadHistory(entry) }) {
                    Icon(
                      Icons.Rounded.FileOpen,
                      contentDescription = "Load into Editor",
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                  IconButton(onClick = { onDeleteHistoryEntry(entry.id) }) {
                    Icon(
                      Icons.Rounded.Delete,
                      contentDescription = "Delete Entry",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    AlertDialog(
      onDismissRequest = { showCreateDialog = false },
      title = { Text("Save New Preset") },
      text = {
        OutlinedTextField(
          value = newPresetName,
          onValueChange = { newPresetName = it },
          label = { Text("Preset Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onSaveCurrentPreset(newPresetName)
            newPresetName = ""
            showCreateDialog = false
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
      },
    )
  }

  val targetToRename = renameTarget
  if (targetToRename != null) {
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Preset") },
      text = {
        OutlinedTextField(
          value = renameInput,
          onValueChange = { renameInput = it },
          label = { Text("New Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenamePreset(targetToRename.id, renameInput)
            renameTarget = null
          }
        ) {
          Text("Rename")
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      },
    )
  }

  if (showClearHistoryConfirm) {
    AlertDialog(
      onDismissRequest = { showClearHistoryConfirm = false },
      title = { Text("Clear Typing History?") },
      text = { Text("This permanently deletes all locally saved recent keyword lists.") },
      confirmButton = {
        Button(
          onClick = {
            onClearHistory()
            showClearHistoryConfirm = false
          }
        ) {
          Text("Clear History")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearHistoryConfirm = false }) { Text("Cancel") }
      },
    )
  }
}
