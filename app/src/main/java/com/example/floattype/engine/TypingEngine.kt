package com.example.floattype.engine

import com.example.floattype.model.TypingMode
import com.example.floattype.model.TypingProgress
import com.example.floattype.model.TypingSettings
import com.example.floattype.model.TypingState
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class FieldCheckResult {
  data class Ready(val packageName: String?, val currentText: String) : FieldCheckResult()
  data class Unavailable(val reason: String) : FieldCheckResult()
}

sealed class InsertionResult {
  data class Success(val targetPackageName: String?) : InsertionResult()
  data class Failure(val reason: String, val isFieldLost: Boolean = true) : InsertionResult()
}

interface TextInputAdapter {
  fun checkFocusedField(): FieldCheckResult
  suspend fun appendText(text: String, autoScroll: Boolean): InsertionResult
  suspend fun performSubmitAction(): Boolean
}

class TypingEngine(
  private val adapter: TextInputAdapter,
  private val settingsFlow: StateFlow<TypingSettings>,
  private val scope: CoroutineScope,
  private val clock: () -> Long = { System.currentTimeMillis() },
  private val random: Random = Random.Default,
) {
  private val _progress = MutableStateFlow(TypingProgress())
  val progress: StateFlow<TypingProgress> = _progress.asStateFlow()

  private var rawInputText: String = ""
  private var activeKeywords: List<String> = emptyList()
  private var activeGraphemes: List<List<String>> = emptyList()
  private var currentIndex: Int = 0
  private var currentCharIndex: Int = 0
  private var currentRepeat: Int = 1
  private var accumulatedElapsedMs: Long = 0L
  private var runSegmentStartMs: Long = 0L
  private var executionJob: Job? = null
  private var idleRefreshJob: Job? = null

  fun updateRawInput(text: String) {
    rawInputText = text
    val currentState = _progress.value.state
    if (currentState == TypingState.IDLE || currentState == TypingState.COMPLETED) {
      idleRefreshJob?.cancel()
      idleRefreshJob = scope.launch {
        delay(250)
        val latestState = _progress.value.state
        if (latestState == TypingState.IDLE || latestState == TypingState.COMPLETED) {
          refreshIdleMetrics()
        }
      }
    }
  }

  fun refreshIdleMetrics() {
    val settings = settingsFlow.value
    val parsed = KeywordParser.parse(rawInputText, settings.separators, settings.typingMode)
    val graphemeCounts =
      if (settings.typingMode == TypingMode.CHARACTER_BY_CHARACTER) {
        parsed.map { KeywordParser.splitGraphemes(it).size }
      } else {
        emptyList()
      }
    val repeats = if (settings.repeatEnabled) settings.repeatCount.coerceAtLeast(1) else 1
    val totalItems = parsed.size * repeats
    _progress.value =
      TypingProgress(
        state = TypingState.IDLE,
        totalKeywords = totalItems,
        completedKeywords = 0,
        remainingKeywords = totalItems,
        currentKeyword = parsed.firstOrNull().orEmpty(),
        currentKeywordIndex = 0,
        currentCharIndex = 0,
        currentKeywordTotalChars = graphemeCounts.firstOrNull() ?: parsed.firstOrNull()?.let { KeywordParser.splitGraphemes(it).size } ?: 0,
        currentRepeatIteration = 1,
        totalRepeatIterations = repeats,
        elapsedTimeMs = 0L,
        estimatedRemainingTimeMs = estimateRemainingTimeMs(parsed, 0, 0, 1, repeats, settings, graphemeCounts),
        statusMessage = if (parsed.isEmpty()) "Enter keywords to begin" else "Ready ($totalItems items)",
      )
  }

  fun start() {
    val settings = settingsFlow.value
    val parsed = KeywordParser.parse(rawInputText, settings.separators, settings.typingMode)
    if (parsed.isEmpty()) {
      _progress.value =
        _progress.value.copy(
          state = TypingState.IDLE,
          statusMessage = "No keywords found",
          errorMessage = "Please enter at least one keyword before starting.",
        )
      return
    }

    val fieldCheck = adapter.checkFocusedField()
    if (fieldCheck is FieldCheckResult.Unavailable) {
      _progress.value =
        _progress.value.copy(
          state = TypingState.ERROR_PAUSED,
          totalKeywords = parsed.size * effectiveRepeats(settings),
          remainingKeywords = parsed.size * effectiveRepeats(settings),
          currentKeyword = parsed.first(),
          statusMessage = "Waiting for text field",
          errorMessage = fieldCheck.reason,
        )
      activeKeywords = parsed
      activeGraphemes = if (settings.typingMode == TypingMode.CHARACTER_BY_CHARACTER) parsed.map { KeywordParser.splitGraphemes(it) } else emptyList()
      currentIndex = 0
      currentCharIndex = 0
      currentRepeat = 1
      accumulatedElapsedMs = 0L
      return
    }

    cancelJobOnly()
    activeKeywords = parsed
    activeGraphemes = if (settings.typingMode == TypingMode.CHARACTER_BY_CHARACTER) parsed.map { KeywordParser.splitGraphemes(it) } else emptyList()
    currentIndex = 0
    currentCharIndex = 0
    currentRepeat = 1
    accumulatedElapsedMs = 0L
    launchExecution(withInitialDelay = true)
  }

  fun resume() {
    val state = _progress.value.state
    if (state != TypingState.PAUSED && state != TypingState.ERROR_PAUSED) return

    if (activeKeywords.isEmpty()) {
      start()
      return
    }

    val fieldCheck = adapter.checkFocusedField()
    if (fieldCheck is FieldCheckResult.Unavailable) {
      _progress.value =
        _progress.value.copy(
          state = TypingState.ERROR_PAUSED,
          statusMessage = "Focus required to resume",
          errorMessage = fieldCheck.reason,
        )
      return
    }

    cancelJobOnly()
    launchExecution(withInitialDelay = false)
  }

  fun pause(reason: String = "Paused by user", isError: Boolean = false) {
    val state = _progress.value.state
    if (state != TypingState.RUNNING && state != TypingState.COUNTDOWN) return

    if (runSegmentStartMs > 0L) {
      accumulatedElapsedMs += (clock() - runSegmentStartMs).coerceAtLeast(0L)
      runSegmentStartMs = 0L
    }
    cancelJobOnly()
    _progress.value =
      _progress.value.copy(
        state = if (isError) TypingState.ERROR_PAUSED else TypingState.PAUSED,
        elapsedTimeMs = accumulatedElapsedMs,
        countdownRemainingMs = 0L,
        statusMessage = if (isError) "Paused (Attention needed)" else "Paused",
        errorMessage = if (isError) reason else null,
      )
  }

  fun onExternalFocusLost(reason: String) {
    val state = _progress.value.state
    if (state == TypingState.RUNNING || state == TypingState.COUNTDOWN) {
      pause(reason = reason, isError = true)
    }
  }

  fun stop() {
    cancelJobOnly()
    runSegmentStartMs = 0L
    accumulatedElapsedMs = 0L
    currentIndex = 0
    currentCharIndex = 0
    currentRepeat = 1
    activeKeywords = emptyList()
    activeGraphemes = emptyList()
    refreshIdleMetrics()
  }

  private fun launchExecution(withInitialDelay: Boolean) {
    executionJob =
      scope.launch {
        try {
          runSegmentStartMs = clock()
          if (withInitialDelay) {
            val initialDelay = settingsFlow.value.effectiveInitialStartDelayMs
            if (initialDelay > 0L) {
              var remaining = initialDelay
              while (remaining > 0L) {
                val fieldCheck = adapter.checkFocusedField()
                if (fieldCheck is FieldCheckResult.Unavailable) {
                  pauseForError(fieldCheck.reason)
                  return@launch
                }
                emitProgress(
                  state = TypingState.COUNTDOWN,
                  statusMessage = "Starting in ${(remaining + 999) / 1000}s...",
                  countdownMs = remaining,
                  targetPkg = (fieldCheck as? FieldCheckResult.Ready)?.packageName,
                )
                val step = minOf(100L, remaining)
                delay(step)
                remaining -= step
              }
            }
          }

          while (true) {
            val settings = settingsFlow.value
            val totalRepeats = effectiveRepeats(settings)
            if (currentRepeat > totalRepeats) {
              break
            }
            if (currentIndex >= activeKeywords.size) {
              currentRepeat++
              currentIndex = 0
              currentCharIndex = 0
              continue
            }

            val keyword = activeKeywords[currentIndex]
            val fieldCheck = adapter.checkFocusedField()
            if (fieldCheck is FieldCheckResult.Unavailable) {
              pauseForError(fieldCheck.reason)
              return@launch
            }
            val targetPkg = (fieldCheck as? FieldCheckResult.Ready)?.packageName

            if (settings.typingMode == TypingMode.CHARACTER_BY_CHARACTER) {
              val graphemes = graphemesFor(currentIndex)
              while (currentCharIndex < graphemes.size) {
                val liveSettings = settingsFlow.value
                // appendTextToFocusedField validates focus before insertion; avoid a second tree lookup.
                emitProgress(
                  state = TypingState.RUNNING,
                  statusMessage = "Typing character ${currentCharIndex + 1}/${graphemes.size}",
                  countdownMs = 0L,
                  targetPkg = targetPkg,
                )

                val grapheme = graphemes[currentCharIndex]
                val result = adapter.appendText(grapheme, liveSettings.autoScrollEnabled)
                when (result) {
                  is InsertionResult.Success -> {
                    currentCharIndex++
                    if (currentCharIndex < graphemes.size) {
                      val charDelay = computeCharacterDelayMs(liveSettings)
                      if (charDelay > 0L) delay(charDelay)
                    }
                  }
                  is InsertionResult.Failure -> {
                    pauseForError(result.reason)
                    return@launch
                  }
                }
              }

              // Append suffix after completing all characters of this keyword
              val afterSettings = settingsFlow.value
              val suffix = KeywordParser.resolveSuffix(afterSettings.afterKeywordAction, afterSettings.customSuffix)
              val hasMoreItems = hasMoreItemsAfter(currentIndex, currentRepeat, totalRepeats)
              if (suffix.isNotEmpty() && (hasMoreItems || afterSettings.afterKeywordAction != com.example.floattype.model.AfterKeywordAction.COMMA)) {
                val suffixResult = adapter.appendText(suffix, afterSettings.autoScrollEnabled)
                if (suffixResult is InsertionResult.Failure) {
                  pauseForError(suffixResult.reason)
                  return@launch
                }
              }
              if (afterSettings.submitAfterKeyword) {
                adapter.performSubmitAction()
              }
            } else {
              emitProgress(
                state = TypingState.RUNNING,
                statusMessage = "Typing \"$keyword\"",
                countdownMs = 0L,
                targetPkg = targetPkg,
              )

              val suffix = KeywordParser.resolveSuffix(settings.afterKeywordAction, settings.customSuffix)
              val hasMoreItems = hasMoreItemsAfter(currentIndex, currentRepeat, totalRepeats)
              val textToType =
                if (suffix.isNotEmpty() && (hasMoreItems || settings.afterKeywordAction != com.example.floattype.model.AfterKeywordAction.COMMA)) {
                  keyword + suffix
                } else {
                  keyword
                }

              val result = adapter.appendText(textToType, settings.autoScrollEnabled)
              when (result) {
                is InsertionResult.Success -> {
                  if (settings.submitAfterKeyword) {
                    adapter.performSubmitAction()
                  }
                }
                is InsertionResult.Failure -> {
                  pauseForError(result.reason)
                  return@launch
                }
              }
            }

            // Keyword completed
            currentIndex++
            currentCharIndex = 0

            val postSettings = settingsFlow.value
            val postRepeats = effectiveRepeats(postSettings)
            val completedNow = ((currentRepeat - 1) * activeKeywords.size) + currentIndex
            val totalNow = activeKeywords.size * postRepeats

            emitProgress(
              state = TypingState.RUNNING,
              statusMessage = if (completedNow >= totalNow) "Finishing..." else "Waiting next keyword...",
              countdownMs = 0L,
              targetPkg = targetPkg,
            )

            if (completedNow < totalNow) {
              val interDelay = computeWordDelayMs(postSettings)
              if (interDelay > 0L) {
                delay(interDelay)
              }
            } else {
              break
            }
          }

          val finalElapsed = accumulatedElapsedMs + (clock() - runSegmentStartMs).coerceAtLeast(0L)
          runSegmentStartMs = 0L
          accumulatedElapsedMs = finalElapsed
          val totalDone = activeKeywords.size * effectiveRepeats(settingsFlow.value)
          _progress.value =
            TypingProgress(
              state = TypingState.COMPLETED,
              totalKeywords = totalDone,
              completedKeywords = totalDone,
              remainingKeywords = 0,
              currentKeyword = activeKeywords.lastOrNull().orEmpty(),
              currentKeywordIndex = activeKeywords.size,
              currentCharIndex = 0,
              currentKeywordTotalChars = 0,
              currentRepeatIteration = effectiveRepeats(settingsFlow.value),
              totalRepeatIterations = effectiveRepeats(settingsFlow.value),
              elapsedTimeMs = finalElapsed,
              estimatedRemainingTimeMs = 0L,
              countdownRemainingMs = 0L,
              statusMessage = "Completed ($totalDone items typed)",
              errorMessage = null,
            )
        } catch (_: CancellationException) {
          // Normal pause/stop cancellation
        }
      }
  }

  private fun pauseForError(reason: String) {
    if (runSegmentStartMs > 0L) {
      accumulatedElapsedMs += (clock() - runSegmentStartMs).coerceAtLeast(0L)
      runSegmentStartMs = 0L
    }
    emitProgress(
      state = TypingState.ERROR_PAUSED,
      statusMessage = "Paused: field unavailable",
      countdownMs = 0L,
      errorMessage = reason,
      targetPkg = null,
    )
  }

  private fun emitProgress(
    state: TypingState,
    statusMessage: String,
    countdownMs: Long,
    errorMessage: String? = null,
    targetPkg: String? = _progress.value.targetPackageName,
  ) {
    val settings = settingsFlow.value
    val totalRepeats = effectiveRepeats(settings)
    val totalItems = activeKeywords.size * totalRepeats
    val completed = (((currentRepeat - 1) * activeKeywords.size) + currentIndex).coerceIn(0, totalItems)
    val remaining = (totalItems - completed).coerceAtLeast(0)
    val currentWord = activeKeywords.getOrNull(currentIndex).orEmpty()
    val totalChars =
      if (settings.typingMode == TypingMode.CHARACTER_BY_CHARACTER) graphemesFor(currentIndex).size
      else KeywordParser.splitGraphemes(currentWord).size
    val elapsed =
      accumulatedElapsedMs +
        if (runSegmentStartMs > 0L) (clock() - runSegmentStartMs).coerceAtLeast(0L) else 0L

    _progress.value =
      TypingProgress(
        state = state,
        totalKeywords = totalItems,
        completedKeywords = completed,
        remainingKeywords = remaining,
        currentKeyword = currentWord,
        currentKeywordIndex = currentIndex,
        currentCharIndex = currentCharIndex,
        currentKeywordTotalChars = totalChars,
        currentRepeatIteration = currentRepeat.coerceAtMost(totalRepeats),
        totalRepeatIterations = totalRepeats,
        elapsedTimeMs = elapsed,
        estimatedRemainingTimeMs =
          estimateRemainingTimeMs(
            keywords = activeKeywords,
            currentIndex = currentIndex,
            currentCharIndex = currentCharIndex,
            currentRepeat = currentRepeat,
            totalRepeats = totalRepeats,
            settings = settings,
            graphemeCounts = if (activeGraphemes.size == activeKeywords.size) activeGraphemes.map { it.size } else emptyList(),
          ),
        countdownRemainingMs = countdownMs,
        statusMessage = statusMessage,
        errorMessage = errorMessage,
        targetPackageName = targetPkg,
      )
  }

  private fun hasMoreItemsAfter(index: Int, repeat: Int, totalRepeats: Int): Boolean {
    return index < activeKeywords.lastIndex || repeat < totalRepeats
  }

  private fun effectiveRepeats(settings: TypingSettings): Int {
    return if (settings.repeatEnabled) settings.repeatCount.coerceAtLeast(1) else 1
  }

  private fun computeWordDelayMs(settings: TypingSettings): Long {
    if (settings.randomDelayEnabled) {
      val minMs = settings.randomDelayMinMs.coerceAtLeast(0L)
      val maxMs = settings.randomDelayMaxMs.coerceAtLeast(minMs)
      return if (minMs == maxMs) minMs else random.nextLong(minMs, maxMs + 1)
    }
    return applyVariation(settings.effectiveWordDelayMs, settings)
  }

  private fun computeCharacterDelayMs(settings: TypingSettings): Long {
    val base = settings.effectiveCharacterDelayMs
    return applyVariation(base, settings)
  }

  private fun applyVariation(baseMs: Long, settings: TypingSettings): Long {
    if (baseMs <= 0L || !settings.speedVariationEnabled || settings.speedVariationPercent <= 0) {
      return baseMs.coerceAtLeast(0L)
    }
    val pct = settings.speedVariationPercent.coerceIn(0, 90) / 100.0
    val delta = (baseMs * pct).roundToLong().coerceAtLeast(1L)
    val minVal = (baseMs - delta).coerceAtLeast(0L)
    val maxVal = baseMs + delta
    return if (minVal == maxVal) minVal else random.nextLong(minVal, maxVal + 1)
  }

  private fun estimateRemainingTimeMs(
    keywords: List<String>,
    currentIndex: Int,
    currentCharIndex: Int,
    currentRepeat: Int,
    totalRepeats: Int,
    settings: TypingSettings,
    graphemeCounts: List<Int> = emptyList(),
  ): Long {
    if (keywords.isEmpty()) return 0L
    val totalItems = keywords.size * totalRepeats
    val completed = (((currentRepeat - 1) * keywords.size) + currentIndex).coerceIn(0, totalItems)
    val remainingItems = (totalItems - completed).coerceAtLeast(0)
    if (remainingItems == 0) return 0L

    val avgWordDelay =
      if (settings.randomDelayEnabled) {
        val minMs = settings.randomDelayMinMs.coerceAtLeast(0L)
        val maxMs = settings.randomDelayMaxMs.coerceAtLeast(minMs)
        (minMs + maxMs) / 2L
      } else {
        settings.effectiveWordDelayMs
      }

    var totalMs = (remainingItems - 1).coerceAtLeast(0) * avgWordDelay

    if (settings.typingMode == TypingMode.CHARACTER_BY_CHARACTER) {
      val charDelay = settings.effectiveCharacterDelayMs
      val counts = if (graphemeCounts.size == keywords.size) graphemeCounts else keywords.map { KeywordParser.splitGraphemes(it).size }
      var remainingChars = 0
      for (rep in currentRepeat..totalRepeats) {
        val startIdx = if (rep == currentRepeat) currentIndex else 0
        for (i in startIdx until keywords.size) {
          val charCount = counts[i]
          remainingChars +=
            if (rep == currentRepeat && i == currentIndex) {
              (charCount - currentCharIndex).coerceAtLeast(0)
            } else {
              charCount
            }
        }
      }
      totalMs += (remainingChars - remainingItems).coerceAtLeast(0) * charDelay
    }

    return totalMs.coerceAtLeast(0L)
  }

  private fun graphemesFor(index: Int): List<String> {
    if (activeGraphemes.size != activeKeywords.size) {
      activeGraphemes = activeKeywords.map { KeywordParser.splitGraphemes(it) }
    }
    return activeGraphemes.getOrNull(index).orEmpty()
  }

  private fun cancelJobOnly() {
    executionJob?.cancel()
    executionJob = null
  }
}
