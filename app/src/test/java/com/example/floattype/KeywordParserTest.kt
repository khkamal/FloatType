package com.example.floattype

import com.example.floattype.engine.KeywordParser
import com.example.floattype.model.SeparatorSettings
import com.example.floattype.model.TypingMode
import org.junit.Assert.assertEquals
import org.junit.Test

class KeywordParserTest {

  @Test
  fun `parses bengali comma-separated keywords accurately`() {
    val input = "আমি,আমরা,আমাদের,তোমাদের"
    val parsed =
      KeywordParser.parse(
        rawText = input,
        separators = SeparatorSettings(useComma = true, useNewLine = false),
        mode = TypingMode.WORD_BY_WORD,
      )
    assertEquals(listOf("আমি", "আমরা", "আমাদের", "তোমাদের"), parsed)
  }

  @Test
  fun `parses multiple separators simultaneously`() {
    val input = "tag1, tag2\ntag3; tag4|tag5"
    val parsed =
      KeywordParser.parse(
        rawText = input,
        separators =
          SeparatorSettings(
            useComma = true,
            useNewLine = true,
            useSemicolon = true,
            useCustomSeparator = true,
            customSeparator = "|",
          ),
        mode = TypingMode.WORD_BY_WORD,
      )
    assertEquals(listOf("tag1", "tag2", "tag3", "tag4", "tag5"), parsed)
  }

  @Test
  fun `preserves entire text in ENTIRE_TEXT mode`() {
    val input = "আমি,আমরা\nআমাদের 🚀"
    val parsed =
      KeywordParser.parse(
        rawText = input,
        separators = SeparatorSettings(useComma = true, useNewLine = true),
        mode = TypingMode.ENTIRE_TEXT,
      )
    assertEquals(listOf(input), parsed)
  }

  @Test
  fun `splits bengali and emoji into intact grapheme clusters`() {
    val graphemes = KeywordParser.splitGraphemes("তোমাদের🔥")
    // "তো" (ত + ো), "মা" (ম + া), "দে" (দ + ে), "র", "🔥" -> 5 user-perceived characters
    assertEquals(listOf("তো", "মা", "দে", "র", "🔥"), graphemes)
  }
}
