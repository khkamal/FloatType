package com.example.floattype.model

enum class TypingMode(val displayName: String, val description: String) {
  WORD_BY_WORD("Word by Word", "Types each parsed keyword sequentially"),
  CHARACTER_BY_CHARACTER("Character by Character", "Types each grapheme one by one"),
  LINE_BY_LINE("Line by Line", "Types each line as a single entry"),
  ENTIRE_TEXT("Entire Text", "Inserts the complete text at once"),
}

enum class DelayUnit(val label: String, val multiplierMs: Long) {
  MILLISECONDS("ms", 1L),
  SECONDS("sec", 1000L),
}

enum class AfterKeywordAction(val displayName: String, val suffix: String) {
  NONE("No action", ""),
  COMMA("Insert comma (,)", ","),
  SPACE("Insert space", " "),
  NEWLINE("Insert newline", "\n"),
  CUSTOM("Custom suffix", ""),
}

enum class ThemeMode(val displayName: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark"),
}

enum class AppLanguage(val displayName: String, val code: String) {
  ENGLISH("English", "en"),
  BENGALI("বাংলা", "bn"),
}

data class SeparatorSettings(
  val useComma: Boolean = true,
  val useNewLine: Boolean = true,
  val useSemicolon: Boolean = false,
  val useCustomSeparator: Boolean = false,
  val customSeparator: String = "|",
  val trimKeywords: Boolean = true,
)

data class OverlayAppearance(
  val bubbleSizeDp: Int = 56,
  val bubbleOpacity: Float = 0.94f,
  val bubbleColorHex: Long = 0xFF4F46E5L,
  val lastX: Int = 24,
  val lastY: Int = 280,
)

data class TypingSettings(
  val typingMode: TypingMode = TypingMode.WORD_BY_WORD,
  val wordDelayValue: Long = 500L,
  val wordDelayUnit: DelayUnit = DelayUnit.MILLISECONDS,
  val characterDelayMs: Long = 65L,
  val initialStartDelayValue: Long = 1000L,
  val initialStartDelayUnit: DelayUnit = DelayUnit.MILLISECONDS,
  val typingSpeedCps: Float = 15f,
  val useSpeedForCharDelay: Boolean = false,
  val speedVariationEnabled: Boolean = false,
  val speedVariationPercent: Int = 20,
  val separators: SeparatorSettings = SeparatorSettings(),
  val afterKeywordAction: AfterKeywordAction = AfterKeywordAction.COMMA,
  val customSuffix: String = "",
  val repeatEnabled: Boolean = false,
  val repeatCount: Int = 1,
  val randomDelayEnabled: Boolean = false,
  val randomDelayMinMs: Long = 300L,
  val randomDelayMaxMs: Long = 900L,
  val autoScrollEnabled: Boolean = false,
  val submitAfterKeyword: Boolean = false,
  val overlayAppearance: OverlayAppearance = OverlayAppearance(),
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val language: AppLanguage = AppLanguage.ENGLISH,
) {
  val effectiveWordDelayMs: Long
    get() = (wordDelayValue.coerceAtLeast(0L) * wordDelayUnit.multiplierMs)

  val effectiveInitialStartDelayMs: Long
    get() = (initialStartDelayValue.coerceAtLeast(0L) * initialStartDelayUnit.multiplierMs)

  val effectiveCharacterDelayMs: Long
    get() {
      val base =
        if (useSpeedForCharDelay && typingSpeedCps > 0f) {
          (1000f / typingSpeedCps).toLong().coerceAtLeast(1L)
        } else {
          characterDelayMs.coerceAtLeast(0L)
        }
      return base
    }
}

enum class TypingState {
  IDLE,
  COUNTDOWN,
  RUNNING,
  PAUSED,
  COMPLETED,
  ERROR_PAUSED,
}

data class TypingProgress(
  val state: TypingState = TypingState.IDLE,
  val totalKeywords: Int = 0,
  val completedKeywords: Int = 0,
  val remainingKeywords: Int = 0,
  val currentKeyword: String = "",
  val currentKeywordIndex: Int = 0,
  val currentCharIndex: Int = 0,
  val currentKeywordTotalChars: Int = 0,
  val currentRepeatIteration: Int = 1,
  val totalRepeatIterations: Int = 1,
  val elapsedTimeMs: Long = 0L,
  val estimatedRemainingTimeMs: Long = 0L,
  val countdownRemainingMs: Long = 0L,
  val statusMessage: String = "Ready",
  val errorMessage: String? = null,
  val targetPackageName: String? = null,
)

data class TypingPreset(
  val id: String,
  val name: String,
  val settings: TypingSettings,
  val updatedAtEpochMs: Long,
)

data class KeywordHistoryEntry(
  val id: String,
  val rawText: String,
  val keywordCount: Int,
  val preview: String,
  val timestampEpochMs: Long,
)

data class PermissionSnapshot(
  val overlayGranted: Boolean = false,
  val accessibilityEnabled: Boolean = false,
  val notificationGranted: Boolean = true,
  val focusedFieldReady: Boolean = false,
  val focusedPackageName: String? = null,
)
