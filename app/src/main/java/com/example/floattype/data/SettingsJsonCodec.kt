package com.example.floattype.data

import com.example.floattype.model.AfterKeywordAction
import com.example.floattype.model.AppLanguage
import com.example.floattype.model.DelayUnit
import com.example.floattype.model.KeywordHistoryEntry
import com.example.floattype.model.OverlayAppearance
import com.example.floattype.model.SeparatorSettings
import com.example.floattype.model.ThemeMode
import com.example.floattype.model.TypingMode
import com.example.floattype.model.TypingPreset
import com.example.floattype.model.TypingSettings
import org.json.JSONArray
import org.json.JSONObject

object SettingsJsonCodec {

  fun encodeSettings(settings: TypingSettings): String {
    val root = JSONObject()
    root.put("typingMode", settings.typingMode.name)
    root.put("wordDelayValue", settings.wordDelayValue)
    root.put("wordDelayUnit", settings.wordDelayUnit.name)
    root.put("characterDelayMs", settings.characterDelayMs)
    root.put("initialStartDelayValue", settings.initialStartDelayValue)
    root.put("initialStartDelayUnit", settings.initialStartDelayUnit.name)
    root.put("typingSpeedCps", settings.typingSpeedCps.toDouble())
    root.put("useSpeedForCharDelay", settings.useSpeedForCharDelay)
    root.put("speedVariationEnabled", settings.speedVariationEnabled)
    root.put("speedVariationPercent", settings.speedVariationPercent)

    val sep = JSONObject()
    sep.put("useComma", settings.separators.useComma)
    sep.put("useNewLine", settings.separators.useNewLine)
    sep.put("useSemicolon", settings.separators.useSemicolon)
    sep.put("useCustomSeparator", settings.separators.useCustomSeparator)
    sep.put("customSeparator", settings.separators.customSeparator)
    sep.put("trimKeywords", settings.separators.trimKeywords)
    root.put("separators", sep)

    root.put("afterKeywordAction", settings.afterKeywordAction.name)
    root.put("customSuffix", settings.customSuffix)
    root.put("repeatEnabled", settings.repeatEnabled)
    root.put("repeatCount", settings.repeatCount)
    root.put("randomDelayEnabled", settings.randomDelayEnabled)
    root.put("randomDelayMinMs", settings.randomDelayMinMs)
    root.put("randomDelayMaxMs", settings.randomDelayMaxMs)
    root.put("autoScrollEnabled", settings.autoScrollEnabled)
    root.put("submitAfterKeyword", settings.submitAfterKeyword)

    val overlay = JSONObject()
    overlay.put("bubbleSizeDp", settings.overlayAppearance.bubbleSizeDp)
    overlay.put("bubbleOpacity", settings.overlayAppearance.bubbleOpacity.toDouble())
    overlay.put("bubbleColorHex", settings.overlayAppearance.bubbleColorHex)
    overlay.put("lastX", settings.overlayAppearance.lastX)
    overlay.put("lastY", settings.overlayAppearance.lastY)
    root.put("overlayAppearance", overlay)

    root.put("themeMode", settings.themeMode.name)
    root.put("language", settings.language.name)
    return root.toString()
  }

  fun decodeSettings(jsonString: String?): TypingSettings {
    if (jsonString.isNullOrBlank()) return TypingSettings()
    return runCatching {
      val root = JSONObject(jsonString)
      val sepJson = root.optJSONObject("separators")
      val overlayJson = root.optJSONObject("overlayAppearance")

      TypingSettings(
        typingMode = enumOrDefault(root.optString("typingMode"), TypingMode.WORD_BY_WORD),
        wordDelayValue = root.optLong("wordDelayValue", 500L).coerceAtLeast(0L),
        wordDelayUnit = enumOrDefault(root.optString("wordDelayUnit"), DelayUnit.MILLISECONDS),
        characterDelayMs = root.optLong("characterDelayMs", 65L).coerceAtLeast(0L),
        initialStartDelayValue = root.optLong("initialStartDelayValue", 1000L).coerceAtLeast(0L),
        initialStartDelayUnit = enumOrDefault(root.optString("initialStartDelayUnit"), DelayUnit.MILLISECONDS),
        typingSpeedCps = root.optDouble("typingSpeedCps", 15.0).toFloat().coerceIn(0.5f, 120f),
        useSpeedForCharDelay = root.optBoolean("useSpeedForCharDelay", false),
        speedVariationEnabled = root.optBoolean("speedVariationEnabled", false),
        speedVariationPercent = root.optInt("speedVariationPercent", 20).coerceIn(0, 90),
        separators =
          if (sepJson != null) {
            SeparatorSettings(
              useComma = sepJson.optBoolean("useComma", true),
              useNewLine = sepJson.optBoolean("useNewLine", true),
              useSemicolon = sepJson.optBoolean("useSemicolon", false),
              useCustomSeparator = sepJson.optBoolean("useCustomSeparator", false),
              customSeparator = sepJson.optString("customSeparator", "|"),
              trimKeywords = sepJson.optBoolean("trimKeywords", true),
            )
          } else {
            SeparatorSettings()
          },
        afterKeywordAction = enumOrDefault(root.optString("afterKeywordAction"), AfterKeywordAction.COMMA),
        customSuffix = root.optString("customSuffix", ""),
        repeatEnabled = root.optBoolean("repeatEnabled", false),
        repeatCount = root.optInt("repeatCount", 1).coerceAtLeast(1),
        randomDelayEnabled = root.optBoolean("randomDelayEnabled", false),
        randomDelayMinMs = root.optLong("randomDelayMinMs", 300L).coerceAtLeast(0L),
        randomDelayMaxMs = root.optLong("randomDelayMaxMs", 900L).coerceAtLeast(0L),
        autoScrollEnabled = root.optBoolean("autoScrollEnabled", false),
        submitAfterKeyword = root.optBoolean("submitAfterKeyword", false),
        overlayAppearance =
          if (overlayJson != null) {
            OverlayAppearance(
              bubbleSizeDp = overlayJson.optInt("bubbleSizeDp", 56).coerceIn(44, 80),
              bubbleOpacity = overlayJson.optDouble("bubbleOpacity", 0.94).toFloat().coerceIn(0.35f, 1.0f),
              bubbleColorHex = overlayJson.optLong("bubbleColorHex", 0xFF4F46E5L),
              lastX = overlayJson.optInt("lastX", 24),
              lastY = overlayJson.optInt("lastY", 280),
            )
          } else {
            OverlayAppearance()
          },
        themeMode = enumOrDefault(root.optString("themeMode"), ThemeMode.SYSTEM),
        language = enumOrDefault(root.optString("language"), AppLanguage.ENGLISH),
      )
    }.getOrDefault(TypingSettings())
  }

  fun encodePresets(presets: List<TypingPreset>): String {
    val array = JSONArray()
    presets.forEach { preset ->
      val obj = JSONObject()
      obj.put("id", preset.id)
      obj.put("name", preset.name)
      obj.put("settingsJson", encodeSettings(preset.settings))
      obj.put("updatedAtEpochMs", preset.updatedAtEpochMs)
      array.put(obj)
    }
    return array.toString()
  }

  fun decodePresets(jsonString: String?): List<TypingPreset> {
    if (jsonString.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(jsonString)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          add(
            TypingPreset(
              id = obj.optString("id"),
              name = obj.optString("name"),
              settings = decodeSettings(obj.optString("settingsJson")),
              updatedAtEpochMs = obj.optLong("updatedAtEpochMs", 0L),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun encodeHistory(entries: List<KeywordHistoryEntry>): String {
    val array = JSONArray()
    entries.forEach { entry ->
      val obj = JSONObject()
      obj.put("id", entry.id)
      obj.put("rawText", entry.rawText)
      obj.put("keywordCount", entry.keywordCount)
      obj.put("preview", entry.preview)
      obj.put("timestampEpochMs", entry.timestampEpochMs)
      array.put(obj)
    }
    return array.toString()
  }

  fun decodeHistory(jsonString: String?): List<KeywordHistoryEntry> {
    if (jsonString.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(jsonString)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          add(
            KeywordHistoryEntry(
              id = obj.optString("id"),
              rawText = obj.optString("rawText"),
              keywordCount = obj.optInt("keywordCount", 0),
              preview = obj.optString("preview"),
              timestampEpochMs = obj.optLong("timestampEpochMs", 0L),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name == raw } ?: default
  }
}
