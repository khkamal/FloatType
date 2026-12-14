package com.example.floattype

import com.example.floattype.data.SettingsJsonCodec
import com.example.floattype.model.AfterKeywordAction
import com.example.floattype.model.DelayUnit
import com.example.floattype.model.SeparatorSettings
import com.example.floattype.model.ThemeMode
import com.example.floattype.model.TypingMode
import com.example.floattype.model.TypingSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsJsonCodecTest {

  @Test
  fun `settings round-trip preserves all fields`() {
    val original =
      TypingSettings(
        typingMode = TypingMode.CHARACTER_BY_CHARACTER,
        wordDelayValue = 3L,
        wordDelayUnit = DelayUnit.SECONDS,
        characterDelayMs = 45L,
        initialStartDelayValue = 1500L,
        typingSpeedCps = 22f,
        useSpeedForCharDelay = true,
        speedVariationEnabled = true,
        speedVariationPercent = 30,
        separators =
          SeparatorSettings(
            useComma = true,
            useNewLine = false,
            useSemicolon = true,
            useCustomSeparator = true,
            customSeparator = "::",
            trimKeywords = false,
          ),
        afterKeywordAction = AfterKeywordAction.CUSTOM,
        customSuffix = " | ",
        repeatEnabled = true,
        repeatCount = 4,
        randomDelayEnabled = true,
        randomDelayMinMs = 250L,
        randomDelayMaxMs = 750L,
        autoScrollEnabled = true,
        submitAfterKeyword = false,
        themeMode = ThemeMode.DARK,
      )

    val json = SettingsJsonCodec.encodeSettings(original)
    val decoded = SettingsJsonCodec.decodeSettings(json)
    assertEquals(original, decoded)
  }
}
