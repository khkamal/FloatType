package com.example.floattype.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.example.floattype.FloatTypeApplication
import com.example.floattype.engine.KeywordParser
import com.example.floattype.model.KeywordHistoryEntry
import com.example.floattype.model.PermissionSnapshot
import com.example.floattype.model.ThemeMode
import com.example.floattype.model.TypingPreset
import com.example.floattype.model.TypingProgress
import com.example.floattype.model.TypingSettings
import kotlinx.coroutines.flow.StateFlow

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val coordinator = (application as FloatTypeApplication).coordinator

  val settings: StateFlow<TypingSettings> = coordinator.settings
  val editorText: StateFlow<String> = coordinator.editorText
  val progress: StateFlow<TypingProgress> = coordinator.progress
  val presets: StateFlow<List<TypingPreset>> = coordinator.presetRepository.presets
  val history: StateFlow<List<KeywordHistoryEntry>> = coordinator.historyRepository.history
  val floatingModeEnabled: StateFlow<Boolean> = coordinator.floatingModeEnabled
  val permissionSnapshot: StateFlow<PermissionSnapshot> = coordinator.permissionSnapshot
  val onboardingCompleted: StateFlow<Boolean> = coordinator.settingsRepository.onboardingCompleted
  val preferencesLoaded: StateFlow<Boolean> = coordinator.settingsRepository.isLoaded

  fun refreshPermissions() {
    coordinator.refreshPermissionSnapshot()
  }

  fun updateEditorText(text: String) {
    coordinator.updateEditorText(text)
  }

  fun pasteFromClipboard(): Boolean {
    val context = getApplication<Application>()
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    val clip: ClipData = clipboard.primaryClip ?: return false
    if (clip.itemCount <= 0) return false
    val pastedText = clip.getItemAt(0).coerceToText(context)?.toString() ?: return false
    if (pastedText.isEmpty()) return false
    val current = editorText.value
    val next =
      if (current.isEmpty()) pastedText
      else if (current.endsWith("\n") || current.endsWith(",")) current + pastedText
      else "$current\n$pastedText"
    coordinator.updateEditorText(next)
    return true
  }

  fun clearEditorText() {
    coordinator.updateEditorText("")
  }

  fun insertSampleKeywords() {
    coordinator.updateEditorText("আমি,আমরা,আমাদের,তোমাদের,FloatType Smart Auto Typer,Android Kotlin 🚀")
  }

  fun parsedKeywords(): List<String> {
    val currentSettings = settings.value
    return KeywordParser.parse(editorText.value, currentSettings.separators, currentSettings.typingMode)
  }

  fun toggleFloatingMode(enabled: Boolean): Boolean {
    return coordinator.setFloatingMode(enabled)
  }

  fun startTyping() = coordinator.startTyping()
  fun pauseTyping() = coordinator.pauseTyping()
  fun resumeTyping() = coordinator.resumeTyping()
  fun stopTyping() = coordinator.stopTyping()

  fun updateSettings(transform: (TypingSettings) -> TypingSettings) {
    coordinator.settingsRepository.updateSettings(transform)
  }

  fun cycleThemeMode() {
    val next =
      when (settings.value.themeMode) {
        ThemeMode.SYSTEM -> ThemeMode.LIGHT
        ThemeMode.LIGHT -> ThemeMode.DARK
        ThemeMode.DARK -> ThemeMode.SYSTEM
      }
    updateSettings { it.copy(themeMode = next) }
  }

  fun savePreset(name: String) {
    coordinator.presetRepository.savePreset(name, settings.value)
  }

  fun loadPreset(preset: TypingPreset) {
    coordinator.settingsRepository.replaceSettings(preset.settings)
  }

  fun renamePreset(id: String, newName: String) {
    coordinator.presetRepository.renamePreset(id, newName)
  }

  fun deletePreset(id: String) {
    coordinator.presetRepository.deletePreset(id)
  }

  fun loadHistoryEntry(entry: KeywordHistoryEntry) {
    coordinator.updateEditorText(entry.rawText)
  }

  fun deleteHistoryEntry(id: String) {
    coordinator.historyRepository.deleteEntry(id)
  }

  fun clearHistory() {
    coordinator.historyRepository.clearHistory()
  }

  fun completeOnboarding() {
    coordinator.settingsRepository.setOnboardingCompleted(true)
  }
}
