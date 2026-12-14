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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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
      val prefs = dataStore.data.first()
      prefs[Keys.SETTINGS_JSON]?.let {
        _settings.value = SettingsJsonCodec.decodeSettings(it)
      }
      prefs[Keys.EDITOR_TEXT]?.let {
        _editorText.value = it
      }
      _onboardingCompleted.value = prefs[Keys.ONBOARDING_COMPLETED] ?: false
      _isLoaded.value = true
    }
  }

  fun updateSettings(transform: (TypingSettings) -> TypingSettings) {
    val updated = transform(_settings.value)
    _settings.value = updated
    scope.launch {
      dataStore.edit { prefs ->
        prefs[Keys.SETTINGS_JSON] = SettingsJsonCodec.encodeSettings(updated)
      }
    }
  }

  fun replaceSettings(newSettings: TypingSettings) {
    _settings.value = newSettings
    scope.launch {
      dataStore.edit { prefs ->
        prefs[Keys.SETTINGS_JSON] = SettingsJsonCodec.encodeSettings(newSettings)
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
      dataStore.edit { prefs ->
        prefs[Keys.EDITOR_TEXT] = text
      }
    }
  }

  fun flushEditorText() {
    editorPersistJob?.cancel()
    val text = _editorText.value
    editorPersistJob = scope.launch {
      dataStore.edit { prefs ->
        prefs[Keys.EDITOR_TEXT] = text
      }
    }
  }

  fun setOnboardingCompleted(completed: Boolean) {
    _onboardingCompleted.value = completed
    scope.launch {
      dataStore.edit { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] = completed
      }
    }
  }
}
