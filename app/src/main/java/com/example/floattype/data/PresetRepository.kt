package com.example.floattype.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.floattype.model.AfterKeywordAction
import com.example.floattype.model.DelayUnit
import com.example.floattype.model.SeparatorSettings
import com.example.floattype.model.TypingMode
import com.example.floattype.model.TypingPreset
import com.example.floattype.model.TypingSettings
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PresetRepository(
  private val dataStore: DataStore<Preferences>,
  private val scope: CoroutineScope,
) {
  private object Keys {
    val PRESETS_JSON = stringPreferencesKey("presets_json")
    val PRESETS_SEEDED = booleanPreferencesKey("presets_seeded")
  }

  private val _presets = MutableStateFlow<List<TypingPreset>>(emptyList())
  val presets: StateFlow<List<TypingPreset>> = _presets.asStateFlow()

  init {
    scope.launch {
      val loaded = withContext(Dispatchers.IO) {
        val prefs = dataStore.data.first()
        Triple(
          prefs[Keys.PRESETS_SEEDED] ?: false,
          SettingsJsonCodec.decodePresets(prefs[Keys.PRESETS_JSON]),
        )
      }
      val seeded = loaded.first
      val stored = loaded.second
      if (!seeded && stored.isEmpty()) {
        val defaults = defaultPresets()
        _presets.value = defaults
        val encoded = withContext(Dispatchers.IO) { SettingsJsonCodec.encodePresets(defaults) }
        withContext(Dispatchers.IO) {
          dataStore.edit { editPrefs ->
            editPrefs[Keys.PRESETS_JSON] = encoded
            editPrefs[Keys.PRESETS_SEEDED] = true
          }
        }
      } else {
        _presets.value = stored
      }
    }
  }

  fun savePreset(name: String, settings: TypingSettings): TypingPreset {
    val cleanName = name.trim().ifEmpty { "Preset ${_presets.value.size + 1}" }
    val preset =
      TypingPreset(
        id = UUID.randomUUID().toString(),
        name = cleanName,
        settings = settings,
        updatedAtEpochMs = System.currentTimeMillis(),
      )
    val updated = listOf(preset) + _presets.value
    persist(updated)
    return preset
  }

  fun renamePreset(id: String, newName: String) {
    val cleanName = newName.trim()
    if (cleanName.isEmpty()) return
    val updated =
      _presets.value.map { preset ->
        if (preset.id == id) {
          preset.copy(name = cleanName, updatedAtEpochMs = System.currentTimeMillis())
        } else {
          preset
        }
      }
    persist(updated)
  }

  fun deletePreset(id: String) {
    val updated = _presets.value.filterNot { it.id == id }
    persist(updated)
  }

  fun getPreset(id: String): TypingPreset? = _presets.value.firstOrNull { it.id == id }

  private fun persist(list: List<TypingPreset>) {
    _presets.value = list
    scope.launch {
      val encoded = withContext(Dispatchers.IO) { SettingsJsonCodec.encodePresets(list) }
      withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
          prefs[Keys.PRESETS_JSON] = encoded
          prefs[Keys.PRESETS_SEEDED] = true
        }
      }
    }
  }

  private fun defaultPresets(): List<TypingPreset> {
    val now = System.currentTimeMillis()
    return listOf(
      TypingPreset(
        id = "starter_yt_tags",
        name = "YouTube Tags (Comma)",
        settings =
          TypingSettings(
            typingMode = TypingMode.WORD_BY_WORD,
            wordDelayValue = 450L,
            wordDelayUnit = DelayUnit.MILLISECONDS,
            initialStartDelayValue = 1000L,
            separators = SeparatorSettings(useComma = true, useNewLine = true),
            afterKeywordAction = AfterKeywordAction.COMMA,
          ),
        updatedAtEpochMs = now,
      ),
      TypingPreset(
        id = "starter_human_char",
        name = "Human-Like Character Typing",
        settings =
          TypingSettings(
            typingMode = TypingMode.CHARACTER_BY_CHARACTER,
            typingSpeedCps = 14f,
            useSpeedForCharDelay = true,
            speedVariationEnabled = true,
            speedVariationPercent = 25,
            randomDelayEnabled = true,
            randomDelayMinMs = 350L,
            randomDelayMaxMs = 850L,
            afterKeywordAction = AfterKeywordAction.SPACE,
          ),
        updatedAtEpochMs = now - 1000L,
      ),
      TypingPreset(
        id = "starter_multiline",
        name = "Multi-Line Snippets",
        settings =
          TypingSettings(
            typingMode = TypingMode.LINE_BY_LINE,
            wordDelayValue = 800L,
            wordDelayUnit = DelayUnit.MILLISECONDS,
            afterKeywordAction = AfterKeywordAction.NEWLINE,
          ),
        updatedAtEpochMs = now - 2000L,
      ),
    )
  }
}
