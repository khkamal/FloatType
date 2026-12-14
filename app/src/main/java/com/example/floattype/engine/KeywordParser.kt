package com.example.floattype.engine

import com.example.floattype.model.AfterKeywordAction
import com.example.floattype.model.SeparatorSettings
import com.example.floattype.model.TypingMode
import java.text.BreakIterator

object KeywordParser {
  private const val LINE_SEPARATOR_PATTERN = "\\r?\\n"
  private val regexCache = object : LinkedHashMap<String, Regex>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Regex>?): Boolean =
      size > 64
  }

  @Synchronized
  private fun cachedRegex(pattern: String): Regex =
    regexCache.getOrPut(pattern) { Regex(pattern) }


  /**
   * Parses raw editor text into an ordered list of keywords/snippets according to the active
   * [TypingMode] and [SeparatorSettings]. Preserves Bengali, English, Unicode, and emoji text
   * without mutating the source text.
   */
  fun parse(
    rawText: String,
    separators: SeparatorSettings,
    mode: TypingMode,
  ): List<String> {
    if (rawText.isEmpty()) return emptyList()

    return when (mode) {
      TypingMode.ENTIRE_TEXT -> {
        if (rawText.isBlank()) emptyList() else listOf(rawText)
      }
      TypingMode.LINE_BY_LINE -> {
        rawText
          .split(cachedRegex(LINE_SEPARATOR_PATTERN))
          .map { if (separators.trimKeywords) it.trim() else it }
          .filter { it.isNotEmpty() }
      }
      TypingMode.WORD_BY_WORD,
      TypingMode.CHARACTER_BY_CHARACTER -> {
        val delimiters = buildList {
          if (separators.useComma) add(",")
          if (separators.useNewLine) {
            add("\r\n")
            add("\n")
          }
          if (separators.useSemicolon) add(";")
          if (separators.useCustomSeparator && separators.customSeparator.isNotEmpty()) {
            add(separators.customSeparator)
          }
        }

        if (delimiters.isEmpty()) {
          val candidate = if (separators.trimKeywords) rawText.trim() else rawText
          return if (candidate.isEmpty()) emptyList() else listOf(candidate)
        }

        // Sort longest-first so multi-character delimiters (e.g. "\r\n" or "::") match cleanly.
        val pattern =
          delimiters
            .distinct()
            .sortedByDescending { it.length }
            .joinToString(separator = "|") { Regex.escape(it) }

        rawText
          .split(cachedRegex(pattern))
          .map { if (separators.trimKeywords) it.trim() else it }
          .filter { it.isNotEmpty() }
      }
    }
  }

  /**
   * Splits [text] into user-perceived Unicode grapheme clusters using [BreakIterator].
   * Ensures Bengali conjuncts/vowel signs (e.g. "তোমাদের", "আমি") and multi-codepoint emojis
   * are never torn apart during character-by-character typing.
   */
  fun splitGraphemes(text: String): List<String> {
    if (text.isEmpty()) return emptyList()
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    val result = ArrayList<String>(text.length)
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
      result.add(text.substring(start, end))
      start = end
      end = iterator.next()
    }
    return result
  }

  fun resolveSuffix(action: AfterKeywordAction, customSuffix: String): String {
    return when (action) {
      AfterKeywordAction.NONE -> ""
      AfterKeywordAction.COMMA -> ","
      AfterKeywordAction.SPACE -> " "
      AfterKeywordAction.NEWLINE -> "\n"
      AfterKeywordAction.CUSTOM -> customSuffix
    }
  }
}
