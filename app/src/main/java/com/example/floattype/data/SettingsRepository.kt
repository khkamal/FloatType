package com.example.floattype.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.floattype.model.TypingSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Context.floatTypeDataStore: DataStore<Preferences> by preferencesDataStore(name = "floattype_prefs")

class SettingsRepository(
  private val dataStore: DataStore<Preferences>,
  private val scope: CoroutineScope,
) {
  private object Keys {
    val SETTINGS_JSON = stringPreferencesKey("settings_json")
    val EDITOR_TEXT = stringPreferencesKey("editor_text")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
  }

  private var editorPersistJob: Job? = null
  private var settingsPersistJob: Job? = null

  private val _settings = MutableStateFlow(TypingSettings())
  val settings: StateFlow<TypingSettings> = _settings.asStateFlow()

  private val _editorText = MutableStateFlow("আমি,আমরা,আমাদের,তোমাদের")
  val editorText: StateFlow<String> = _editorText.asStateFlow()

  private val _onboardingCompleted = MutableStateFlow(false)
  val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

  private val _isLoaded = MutableStateFlow(false)
  val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

  init {
    scope.launch {
      val loaded = withContext(Dispatchers.IO) {
        val prefs = dataStore.data.first()
        Triple(
          prefs[Keys.SETTINGS_JSON]?.let(SettingsJsonCodec::decodeSettings) ?: TypingSettings(),
          prefs[Keys.EDITOR_TEXT] ?: "আমি,আমরা,আমাদের,তোমাদের",
          prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        )
      }
      _settings.value = loaded.first
      _editorText.value = loaded.second
      _onboardingCompleted.value = loaded.third
      _isLoaded.value = true
    }
  }

  fun updateSettings(transform: (TypingSettings) -> TypingSettings) {
    val updated = transform(_settings.value)
    _settings.value = updated
    persistSettings(updated)
  }

  fun replaceSettings(newSettings: TypingSettings) {
    _settings.value = newSettings
    persistSettings(newSettings)
  }

  private fun persistSettings(settings: TypingSettings) {
    settingsPersistJob?.cancel()
    settingsPersistJob = scope.launch {
      delay(250)
      val encoded = withContext(Dispatchers.IO) { SettingsJsonCodec.encodeSettings(settings) }
      withContext(Dispatchers.IO) {
        dataStore.edit { prefs -> prefs[Keys.SETTINGS_JSON] = encoded }
      }
    }
  }

  fun saveOverlayPosition(x: Int, y: Int) {
    updateSettings { current ->
      current.copy(
        overlayAppearance = current.overlayAppearance.copy(lastX = x, lastY = y)
      )
    }
  }

  fun setEditorText(text: String) {
    _editorText.value = text
    editorPersistJob?.cancel()
    editorPersistJob = scope.launch {
      delay(350)
      withContext(Dispatchers.IO) {
        dataStore.edit { prefs -> prefs[Keys.EDITOR_TEXT] = text }
      }
    }
  }

  fun flushEditorText() {
    editorPersistJob?.cancel()
    val text = _editorText.value
    editorPersistJob = scope.launch {
      withContext(Dispatchers.IO) {
        dataStore.edit { prefs -> prefs[Keys.EDITOR_TEXT] = text }
      }
    }
  }

  fun setOnboardingCompleted(completed: Boolean) {
    _onboardingCompleted.value = completed
    scope.launch {
      withContext(Dispatchers.IO) {
        dataStore.edit { prefs -> prefs[Keys.ONBOARDING_COMPLETED] = completed }
      }
    }
  }
}
