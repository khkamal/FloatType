package com.example.floattype.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.floattype.engine.KeywordParser
import com.example.floattype.model.PermissionSnapshot
import com.example.floattype.model.TypingProgress
import com.example.floattype.model.TypingSettings
import com.example.floattype.model.TypingState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoseDanger

@Composable
fun KeywordEditorScreen(
  strings: UiStrings,
  editorText: String,
  settings: TypingSettings,
  progress: TypingProgress,
  permissions: PermissionSnapshot,
  onEditorTextChange: (String) -> Unit,
  onPasteClick: () -> Unit,
  onClearClick: () -> Unit,
  onSampleClick: () -> Unit,
  onSavePreset: (String) -> Unit,
  onStartTyping: () -> Unit,
  onPauseTyping: () -> Unit,
  onResumeTyping: () -> Unit,
  onStopTyping: () -> Unit,
  onOpenPermissions: () -> Unit,
) {
  val parsedKeywords =
    remember(editorText, settings.separators, settings.typingMode) {
      KeywordParser.parse(editorText, settings.separators, settings.typingMode)
    }

  var showSavePresetDialog by remember { mutableStateOf(false) }
  var presetNameInput by remember { mutableStateOf("") }
  var showSandbox by remember { mutableStateOf(false) }
  var sandboxText by remember { mutableStateOf("") }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Missing permission alert banner
    if (!permissions.overlayGranted || !permissions.accessibilityEnabled) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = AmberWarning.copy(alpha = 0.14f),
        modifier =
          Modifier
            .fillMaxWidth()
            .border(1.dp, AmberWarning.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenPermissions),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = AmberWarning,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Setup Required",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
            val missing = buildList {
              if (!permissions.overlayGranted) add("Floating Overlay")
              if (!permissions.accessibilityEnabled) add("Accessibility Service")
            }.joinToString(" & ")
            Text(
              text = "Enable $missing to auto-type over other apps. Tap to configure.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // 1. Live Dashboard Card
    DashboardCard(
      strings = strings,
      progress = progress,
      onStart = onStartTyping,
      onPause = onPauseTyping,
      onResume = onResumeTyping,
      onStop = onStopTyping,
    )

    // 2. Keyword & Text Editor Card
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
      modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.editorTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = String.format(strings.detectedKeywordsFormat, parsedKeywords.size),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
          value = editorText,
          onValueChange = onEditorTextChange,
          placeholder = {
            Text(
              text = strings.editorHint,
              style = MaterialTheme.typography.bodyMedium,
            )
          },
          modifier = Modifier.fillMaxWidth().heightIn(min = 148.dp, max = 260.dp),
          shape = RoundedCornerShape(14.dp),
          singleLine = false,
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Action Toolbar: Paste, Sample, Clear, Save Preset
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(onClick = onPasteClick) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.paste)
          }
          FilledTonalButton(onClick = onSampleClick) {
            Text(strings.sample)
          }
          OutlinedButton(onClick = onClearClick, enabled = editorText.isNotEmpty()) {
            Icon(Icons.Rounded.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.clear)
          }
          OutlinedButton(onClick = { showSavePresetDialog = true }) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.savePreset)
          }
        }

        // Detected keyword preview strip
        if (parsedKeywords.isNotEmpty()) {
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            parsedKeywords.take(12).forEachIndexed { idx, kw ->
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = "${idx + 1}. $kw",
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  maxLines = 1,
                )
              }
            }
            if (parsedKeywords.size > 12) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
              ) {
                Text(
                  text = "+${parsedKeywords.size - 12} more",
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }
        }
      }
    }

    // 3. In-App Test Sandbox Card
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clickable { showSandbox = !showSandbox },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Science,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = strings.testSandboxTitle,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Icon(
            imageVector = if (showSandbox) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
          )
        }

        AnimatedVisibility(visible = showSandbox) {
          Column {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
              value = sandboxText,
              onValueChange = { sandboxText = it },
              placeholder = { Text(strings.testSandboxHint) },
              modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
              shape = RoundedCornerShape(12.dp),
            )
            if (sandboxText.isNotEmpty()) {
              Spacer(modifier = Modifier.height(6.dp))
              TextButton(onClick = { sandboxText = "" }) {
                Text("Clear Test Box")
              }
            }
          }
        }
      }
    }
  }

  if (showSavePresetDialog) {
    AlertDialog(
      onDismissRequest = { showSavePresetDialog = false },
      title = { Text("Save Settings as Preset") },
      text = {
        OutlinedTextField(
          value = presetNameInput,
          onValueChange = { presetNameInput = it },
          label = { Text("Preset Name") },
          placeholder = { Text("e.g. YouTube Bengali Tags") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onSavePreset(presetNameInput)
            presetNameInput = ""
            showSavePresetDialog = false
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSavePresetDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun DashboardCard(
  strings: UiStrings,
  progress: TypingProgress,
  onStart: () -> Unit,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onStop: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier.fillMaxWidth().animateContentSize(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = strings.dashboardTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )

        val (badgeLabel, badgeColor) =
          when (progress.state) {
            TypingState.IDLE -> "IDLE" to MaterialTheme.colorScheme.onSurfaceVariant
            TypingState.COUNTDOWN -> "STARTING" to MaterialTheme.colorScheme.primary
            TypingState.RUNNING -> "TYPING" to EmeraldSuccess
            TypingState.PAUSED -> "PAUSED" to AmberWarning
            TypingState.ERROR_PAUSED -> "ATTENTION" to RoseDanger
            TypingState.COMPLETED -> "COMPLETED" to EmeraldSuccess
          }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = badgeColor.copy(alpha = 0.14f),
        ) {
          Text(
            text = badgeLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = badgeColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Current Keyword Spotlight
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text(
            text = strings.currentKeyword,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = progress.currentKeyword.ifEmpty { "—" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = progress.statusMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      val fraction =
        if (progress.totalKeywords > 0) {
          (progress.completedKeywords.toFloat() / progress.totalKeywords.toFloat()).coerceIn(0f, 1f)
        } else {
          0f
        }
      LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
      )

      Spacer(modifier = Modifier.height(10.dp))

      // Metrics grid row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricBox(
          label = strings.totalKeywords,
          value = progress.totalKeywords.toString(),
          modifier = Modifier.weight(1f),
        )
        MetricBox(
          label = strings.completedKeywords,
          value = progress.completedKeywords.toString(),
          modifier = Modifier.weight(1f),
        )
        MetricBox(
          label = strings.remainingKeywords,
          value = progress.remainingKeywords.toString(),
          modifier = Modifier.weight(1f),
        )
        MetricBox(
          label = strings.elapsedTime,
          value = formatDuration(progress.elapsedTimeMs),
          modifier = Modifier.weight(1.1f),
        )
        MetricBox(
          label = strings.estRemaining,
          value = formatDuration(progress.estimatedRemainingTimeMs),
          modifier = Modifier.weight(1.1f),
        )
      }

      if (progress.errorMessage != null) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = progress.errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Control buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when (progress.state) {
          TypingState.IDLE,
          TypingState.COMPLETED -> {
            Button(
              onClick = onStart,
              modifier = Modifier.weight(1.5f),
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
            ) {
              Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(strings.run, fontWeight = FontWeight.Bold)
            }
          }
          TypingState.RUNNING,
          TypingState.COUNTDOWN -> {
            Button(
              onClick = onPause,
              modifier = Modifier.weight(1.5f),
              colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
            ) {
              Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(strings.pause, fontWeight = FontWeight.Bold)
            }
          }
          TypingState.PAUSED,
          TypingState.ERROR_PAUSED -> {
            Button(
              onClick = onResume,
              modifier = Modifier.weight(1.5f),
            ) {
              Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(strings.resume, fontWeight = FontWeight.Bold)
            }
          }
        }

        val canStop =
          progress.state != TypingState.IDLE && progress.state != TypingState.COMPLETED
        OutlinedButton(
          onClick = onStop,
          enabled = canStop,
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(strings.stop)
        }
      }
    }
  }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private fun formatDuration(ms: Long): String {
  val totalSec = (ms.coerceAtLeast(0L) / 1000L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return "%02d:%02d".format(mins, secs)
}
