package com.example.floattype.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.floattype.model.AfterKeywordAction
import com.example.floattype.model.AppLanguage
import com.example.floattype.model.DelayUnit
import com.example.floattype.model.ThemeMode
import com.example.floattype.model.TypingMode
import com.example.floattype.model.TypingSettings

private val BubbleColorPalette =
  listOf(
    0xFF4F46E5L to "Indigo",
    0xFF0D9488L to "Teal",
    0xFF10B981L to "Emerald",
    0xFFEC4899L to "Rose",
    0xFFF59E0BL to "Amber",
    0xFF1E293BL to "Slate",
  )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  settings: TypingSettings,
  onUpdateSettings: ((TypingSettings) -> TypingSettings) -> Unit,
) {
  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // 1. Typing Mode
    SectionCard(title = "1. Typing Mode", subtitle = "Choose how FloatType injects keywords") {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TypingMode.entries.forEach { mode ->
          val selected = settings.typingMode == mode
          Surface(
            shape = RoundedCornerShape(12.dp),
            color =
              if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onUpdateSettings { it.copy(typingMode = mode) } },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = selected,
                onClick = { onUpdateSettings { it.copy(typingMode = mode) } },
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column {
                Text(
                  text = mode.displayName,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = mode.description,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    // 2. Delays & Typing Speed
    SectionCard(title = "2–5. Delays & Typing Speed", subtitle = "Editable before or during a session") {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DelayWithUnitInput(
          label = "Word / Keyword Delay",
          value = settings.wordDelayValue,
          unit = settings.wordDelayUnit,
          onValueChange = { v -> onUpdateSettings { it.copy(wordDelayValue = v) } },
          onUnitChange = { u -> onUpdateSettings { it.copy(wordDelayUnit = u) } },
        )

        NumericLongInput(
          label = "Character Delay (ms)",
          value = settings.characterDelayMs,
          enabled = !settings.useSpeedForCharDelay,
          onValueChange = { v -> onUpdateSettings { it.copy(characterDelayMs = v) } },
        )

        DelayWithUnitInput(
          label = "Initial Start Delay",
          value = settings.initialStartDelayValue,
          unit = settings.initialStartDelayUnit,
          onValueChange = { v -> onUpdateSettings { it.copy(initialStartDelayValue = v) } },
          onUnitChange = { u -> onUpdateSettings { it.copy(initialStartDelayUnit = u) } },
        )

        // Typing speed CPS + optional variation
        RowSwitch(
          title = "Derive Character Delay from Speed (CPS)",
          subtitle = "Currently ${settings.typingSpeedCps.toInt()} chars/sec (~${settings.effectiveCharacterDelayMs} ms)",
          checked = settings.useSpeedForCharDelay,
          onCheckedChange = { checked ->
            onUpdateSettings { it.copy(useSpeedForCharDelay = checked) }
          },
        )

        NumericFloatInput(
          label = "Typing Speed (Characters / sec)",
          value = settings.typingSpeedCps,
          onValueChange = { cps ->
            onUpdateSettings { it.copy(typingSpeedCps = cps.coerceIn(0.5f, 120f)) }
          },
        )

        Slider(
          value = settings.typingSpeedCps.coerceIn(1f, 60f),
          onValueChange = { cps ->
            onUpdateSettings { it.copy(typingSpeedCps = cps) }
          },
          valueRange = 1f..60f,
        )

        RowSwitch(
          title = "Random Speed Variation",
          subtitle = "Adds natural ±${settings.speedVariationPercent}% jitter to speed & delays",
          checked = settings.speedVariationEnabled,
          onCheckedChange = { checked ->
            onUpdateSettings { it.copy(speedVariationEnabled = checked) }
          },
        )

        AnimatedVisibility(visible = settings.speedVariationEnabled) {
          Column {
            Text(
              text = "Variation: ±${settings.speedVariationPercent}%",
              style = MaterialTheme.typography.labelMedium,
            )
            Slider(
              value = settings.speedVariationPercent.toFloat(),
              onValueChange = { pct ->
                onUpdateSettings { it.copy(speedVariationPercent = pct.toInt().coerceIn(5, 80)) }
              },
              valueRange = 5f..80f,
            )
          }
        }
      }
    }

    // 6. Separators
    SectionCard(title = "6. Keyword Separators", subtitle = "Select one or multiple separators") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FilterChip(
            selected = settings.separators.useComma,
            onClick = {
              onUpdateSettings {
                it.copy(separators = it.separators.copy(useComma = !it.separators.useComma))
              }
            },
            label = { Text("Comma (,)") },
          )
          FilterChip(
            selected = settings.separators.useNewLine,
            onClick = {
              onUpdateSettings {
                it.copy(separators = it.separators.copy(useNewLine = !it.separators.useNewLine))
              }
            },
            label = { Text("New Line (↵)") },
          )
          FilterChip(
            selected = settings.separators.useSemicolon,
            onClick = {
              onUpdateSettings {
                it.copy(separators = it.separators.copy(useSemicolon = !it.separators.useSemicolon))
              }
            },
            label = { Text("Semicolon (;)") },
          )
          FilterChip(
            selected = settings.separators.useCustomSeparator,
            onClick = {
              onUpdateSettings {
                it.copy(
                  separators =
                    it.separators.copy(useCustomSeparator = !it.separators.useCustomSeparator)
                )
              }
            },
            label = { Text("Custom") },
          )
        }

        AnimatedVisibility(visible = settings.separators.useCustomSeparator) {
          OutlinedTextField(
            value = settings.separators.customSeparator,
            onValueChange = { sep ->
              onUpdateSettings { it.copy(separators = it.separators.copy(customSeparator = sep)) }
            },
            label = { Text("Custom Separator") },
            placeholder = { Text("e.g. | or ::") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        RowSwitch(
          title = "Trim surrounding spaces",
          subtitle = "Cleans spaces right around separators",
          checked = settings.separators.trimKeywords,
          onCheckedChange = { trim ->
            onUpdateSettings { it.copy(separators = it.separators.copy(trimKeywords = trim)) }
          },
        )
      }
    }

    // 7. After Each Keyword
    SectionCard(title = "7. After Each Keyword", subtitle = "Optional suffix appended after each typed keyword") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AfterKeywordAction.entries.forEach { action ->
            FilterChip(
              selected = settings.afterKeywordAction == action,
              onClick = { onUpdateSettings { it.copy(afterKeywordAction = action) } },
              label = { Text(action.displayName) },
            )
          }
        }

        AnimatedVisibility(visible = settings.afterKeywordAction == AfterKeywordAction.CUSTOM) {
          OutlinedTextField(
            value = settings.customSuffix,
            onValueChange = { suffix -> onUpdateSettings { it.copy(customSuffix = suffix) } },
            label = { Text("Custom Suffix") },
            placeholder = { Text("e.g. , ") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        RowSwitch(
          title = "Press Enter / Submit after keyword",
          subtitle = "Disabled by default so YouTube or forms are never submitted accidentally",
          checked = settings.submitAfterKeyword,
          onCheckedChange = { submit ->
            onUpdateSettings { it.copy(submitAfterKeyword = submit) }
          },
        )
      }
    }

    // 8, 9, 10: Repeat, Random Delay, Auto Scroll
    SectionCard(title = "8–10. Repeat, Random Delay & Scroll") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RowSwitch(
          title = "Repeat Keyword List",
          subtitle = "Loop through all keywords multiple times",
          checked = settings.repeatEnabled,
          onCheckedChange = { enabled ->
            onUpdateSettings { it.copy(repeatEnabled = enabled) }
          },
        )

        AnimatedVisibility(visible = settings.repeatEnabled) {
          NumericLongInput(
            label = "Repeat Count",
            value = settings.repeatCount.toLong(),
            onValueChange = { count ->
              onUpdateSettings { it.copy(repeatCount = count.toInt().coerceIn(1, 999)) }
            },
          )
        }

        RowSwitch(
          title = "Random Delay Range",
          subtitle = "Overrides fixed Word Delay with random min–max delay",
          checked = settings.randomDelayEnabled,
          onCheckedChange = { enabled ->
            onUpdateSettings { it.copy(randomDelayEnabled = enabled) }
          },
        )

        AnimatedVisibility(visible = settings.randomDelayEnabled) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            NumericLongInput(
              label = "Min Delay (ms)",
              value = settings.randomDelayMinMs,
              modifier = Modifier.weight(1f),
              onValueChange = { minVal ->
                onUpdateSettings {
                  it.copy(
                    randomDelayMinMs = minVal,
                    randomDelayMaxMs = maxOf(minVal, it.randomDelayMaxMs),
                  )
                }
              },
            )
            NumericLongInput(
              label = "Max Delay (ms)",
              value = settings.randomDelayMaxMs,
              modifier = Modifier.weight(1f),
              onValueChange = { maxVal ->
                onUpdateSettings {
                  it.copy(randomDelayMaxMs = maxOf(maxVal, it.randomDelayMinMs))
                }
              },
            )
          }
        }

        RowSwitch(
          title = "Auto Scroll Target Field",
          subtitle = "Keeps long text fields scrolled into view while typing",
          checked = settings.autoScrollEnabled,
          onCheckedChange = { enabled ->
            onUpdateSettings { it.copy(autoScrollEnabled = enabled) }
          },
        )
      }
    }

    // Floating Bubble Customization
    SectionCard(title = "Floating Bubble Appearance", subtitle = "Live updates when overlay is active") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Live Bubble Preview
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text(
              text = "Size: ${settings.overlayAppearance.bubbleSizeDp} dp",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Opacity: ${(settings.overlayAppearance.bubbleOpacity * 100).toInt()}%",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Box(
            modifier =
              Modifier
                .size(settings.overlayAppearance.bubbleSizeDp.dp)
                .alpha(settings.overlayAppearance.bubbleOpacity)
                .clip(CircleShape)
                .background(Color(settings.overlayAppearance.bubbleColorHex))
                .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "FT",
              color = Color.White,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 14.sp,
            )
          }
        }

        Text("Bubble Size", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = settings.overlayAppearance.bubbleSizeDp.toFloat(),
          onValueChange = { dpVal ->
            onUpdateSettings {
              it.copy(
                overlayAppearance = it.overlayAppearance.copy(bubbleSizeDp = dpVal.toInt().coerceIn(44, 80))
              )
            }
          },
          valueRange = 44f..80f,
        )

        Text("Bubble Opacity", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = settings.overlayAppearance.bubbleOpacity,
          onValueChange = { alpha ->
            onUpdateSettings {
              it.copy(
                overlayAppearance = it.overlayAppearance.copy(bubbleOpacity = alpha.coerceIn(0.35f, 1f))
              )
            }
          },
          valueRange = 0.35f..1f,
        )

        Text("Bubble Color", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          BubbleColorPalette.forEach { (hex, name) ->
            val selected = settings.overlayAppearance.bubbleColorHex == hex
            Box(
              modifier =
                Modifier
                  .size(36.dp)
                  .clip(CircleShape)
                  .background(Color(hex))
                  .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.5f),
                    shape = CircleShape,
                  )
                  .clickable {
                    onUpdateSettings {
                      it.copy(overlayAppearance = it.overlayAppearance.copy(bubbleColorHex = hex))
                    }
                  },
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Box(
                  modifier = Modifier.size(10.dp).clip(CircleShape).background(Color.White)
                )
              }
            }
          }
        }
      }
    }

    // Theme & Language
    SectionCard(title = "Appearance & Language") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Theme", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ThemeMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.themeMode == mode,
              onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
              label = { Text(mode.displayName) },
            )
          }
        }

        Text("Interface Language", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AppLanguage.entries.forEach { lang ->
            FilterChip(
              selected = settings.language == lang,
              onClick = { onUpdateSettings { it.copy(language = lang) } },
              label = { Text(lang.displayName) },
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
private fun SectionCard(
  title: String,
  subtitle: String? = null,
  content: @Composable () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      content()
    }
  }
}

@Composable
private fun RowSwitch(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable { onCheckedChange(!checked) }
        .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
private fun DelayWithUnitInput(
  label: String,
  value: Long,
  unit: DelayUnit,
  onValueChange: (Long) -> Unit,
  onUnitChange: (DelayUnit) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    NumericLongInput(
      label = label,
      value = value,
      onValueChange = onValueChange,
      modifier = Modifier.weight(1f),
    )
    DelayUnit.entries.forEach { u ->
      FilterChip(
        selected = unit == u,
        onClick = { onUnitChange(u) },
        label = { Text(u.label) },
      )
    }
  }
}

@Composable
private fun NumericLongInput(
  label: String,
  value: Long,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onValueChange: (Long) -> Unit,
) {
  var textBuffer by remember(value) { mutableStateOf(value.toString()) }
  LaunchedEffect(value) {
    if (textBuffer.toLongOrNull() != value && textBuffer.isNotEmpty()) {
      textBuffer = value.toString()
    }
  }

  OutlinedTextField(
    value = textBuffer,
    onValueChange = { raw ->
      val digitsOnly = raw.filter { it.isDigit() }.take(7)
      textBuffer = digitsOnly
      val parsed = digitsOnly.toLongOrNull()
      if (parsed != null) {
        onValueChange(parsed.coerceAtLeast(0L))
      }
    },
    label = { Text(label) },
    enabled = enabled,
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
  )
}

@Composable
private fun NumericFloatInput(
  label: String,
  value: Float,
  onValueChange: (Float) -> Unit,
) {
  var textBuffer by remember { mutableStateOf("%.1f".format(value)) }
  LaunchedEffect(value) {
    val currentParsed = textBuffer.toFloatOrNull()
    if (currentParsed == null || kotlin.math.abs(currentParsed - value) > 0.05f) {
      textBuffer = "%.1f".format(value)
    }
  }
  OutlinedTextField(
    value = textBuffer,
    onValueChange = { raw ->
      val filtered = raw.filter { it.isDigit() || it == '.' }.take(6)
      textBuffer = filtered
      val parsed = filtered.toFloatOrNull()
      if (parsed != null && parsed > 0f) {
        onValueChange(parsed)
      }
    },
    label = { Text(label) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
  )
}
