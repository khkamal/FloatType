package com.example.floattype.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.floattype.model.KeywordHistoryEntry
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryRepository(
  private val dataStore: DataStore<Preferences>,
  private val scope: CoroutineScope,
) {
  private object Keys {
    val HISTORY_JSON = stringPreferencesKey("keyword_history_json")
  }

  private val _history = MutableStateFlow<List<KeywordHistoryEntry>>(emptyList())
  val history: StateFlow<List<KeywordHistoryEntry>> = _history.asStateFlow()

  init {
    scope.launch {
      val loaded = withContext(Dispatchers.IO) {
        val prefs = dataStore.data.first()
        SettingsJsonCodec.decodeHistory(prefs[Keys.HISTORY_JSON])
      }
      _history.value = loaded
    }
  }

  fun recordList(rawText: String, keywordCount: Int) {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty() || keywordCount <= 0) return

    val singleLinePreview = trimmed.replace(Regex("\\s+"), " ").take(90)
    val entry =
      KeywordHistoryEntry(
        id = UUID.randomUUID().toString(),
        rawText = rawText,
        keywordCount = keywordCount,
        preview = singleLinePreview,
        timestampEpochMs = System.currentTimeMillis(),
      )

    val deduplicated = _history.value.filterNot { it.rawText == rawText }
    val updated = (listOf(entry) + deduplicated).take(40)
    persist(updated)
  }

  fun deleteEntry(id: String) {
    persist(_history.value.filterNot { it.id == id })
  }

  fun clearHistory() {
    persist(emptyList())
  }

  private fun persist(list: List<KeywordHistoryEntry>) {
    _history.value = list
    scope.launch {
      val encoded = withContext(Dispatchers.IO) { SettingsJsonCodec.encodeHistory(list) }
      withContext(Dispatchers.IO) {
        dataStore.edit { prefs -> prefs[Keys.HISTORY_JSON] = encoded }
      }
    }
  }
}
