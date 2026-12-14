package com.example.floattype

import com.example.floattype.engine.FieldCheckResult
import com.example.floattype.engine.InsertionResult
import com.example.floattype.engine.TextInputAdapter
import com.example.floattype.engine.TypingEngine
import com.example.floattype.model.AfterKeywordAction
import com.example.floattype.model.DelayUnit
import com.example.floattype.model.TypingMode
import com.example.floattype.model.TypingSettings
import com.example.floattype.model.TypingState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeTextInputAdapter : TextInputAdapter {
  val buffer = StringBuilder()
  var fieldReady: Boolean = true
  var failAfterWrites: Int? = null
  var writeCount: Int = 0
  var submitCount: Int = 0

  override fun checkFocusedField(): FieldCheckResult {
    return if (fieldReady) {
      FieldCheckResult.Ready("com.google.android.youtube", buffer.toString())
    } else {
      FieldCheckResult.Unavailable("No focused field")
    }
  }

  override suspend fun appendText(text: String, autoScroll: Boolean): InsertionResult {
    if (!fieldReady) {
      return InsertionResult.Failure("Focus lost", isFieldLost = true)
    }
    val limit = failAfterWrites
    if (limit != null && writeCount >= limit) {
      fieldReady = false
      return InsertionResult.Failure("Field detached", isFieldLost = true)
    }
    writeCount++
    buffer.append(text)
    return InsertionResult.Success("com.google.android.youtube")
  }

  override suspend fun performSubmitAction(): Boolean {
    submitCount++
    return true
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TypingEngineTest {

  @Test
  fun `word by word types bengali keywords with comma suffix without auto-submitting`() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val engineScope = TestScope(dispatcher)
    val adapter = FakeTextInputAdapter()
    val settings =
      MutableStateFlow(
        TypingSettings(
          typingMode = TypingMode.WORD_BY_WORD,
          wordDelayValue = 100L,
          wordDelayUnit = DelayUnit.MILLISECONDS,
          initialStartDelayValue = 0L,
          afterKeywordAction = AfterKeywordAction.COMMA,
          submitAfterKeyword = false,
        )
      )

    val engine = TypingEngine(adapter, settings, engineScope)
    engine.updateRawInput("আমি,আমরা,আমাদের,তোমাদের")
    engine.start()
    engineScope.advanceUntilIdle()

    assertEquals(TypingState.COMPLETED, engine.progress.value.state)
    assertEquals("আমি,আমরা,আমাদের,তোমাদের", adapter.buffer.toString())
    assertEquals(0, adapter.submitCount)
    assertEquals(4, engine.progress.value.completedKeywords)
    assertEquals(0, engine.progress.value.remainingKeywords)
  }

  @Test
  fun `character by character types graphemes cleanly and preserves progress across focus loss`() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val engineScope = TestScope(dispatcher)
    val adapter = FakeTextInputAdapter().apply { failAfterWrites = 2 }
    val settings =
      MutableStateFlow(
        TypingSettings(
          typingMode = TypingMode.CHARACTER_BY_CHARACTER,
          wordDelayValue = 10L,
          characterDelayMs = 10L,
          initialStartDelayValue = 0L,
          afterKeywordAction = AfterKeywordAction.SPACE,
        )
      )

    val engine = TypingEngine(adapter, settings, engineScope)
    engine.updateRawInput("আমি,তুমি")
    engine.start()
    engineScope.advanceUntilIdle()

    // Should pause in ERROR_PAUSED after typing "আ" and "মি" (2 writes)
    assertEquals(TypingState.ERROR_PAUSED, engine.progress.value.state)
    assertTrue(adapter.buffer.toString().startsWith("আমি"))

    // Restore focus and resume without losing or duplicating text
    adapter.failAfterWrites = null
    adapter.fieldReady = true
    engine.resume()
    engineScope.advanceUntilIdle()

    assertEquals(TypingState.COMPLETED, engine.progress.value.state)
    assertEquals("আমি তুমি ", adapter.buffer.toString())
  }

  @Test
  fun `repeat mode types configured iterations`() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val engineScope = TestScope(dispatcher)
    val adapter = FakeTextInputAdapter()
    val settings =
      MutableStateFlow(
        TypingSettings(
          typingMode = TypingMode.WORD_BY_WORD,
          wordDelayValue = 10L,
          initialStartDelayValue = 0L,
          afterKeywordAction = AfterKeywordAction.SPACE,
          repeatEnabled = true,
          repeatCount = 2,
        )
      )

    val engine = TypingEngine(adapter, settings, engineScope)
    engine.updateRawInput("alpha,beta")
    engine.start()
    engineScope.advanceUntilIdle()

    assertEquals(TypingState.COMPLETED, engine.progress.value.state)
    assertEquals(4, engine.progress.value.completedKeywords)
    assertEquals("alpha beta alpha beta ", adapter.buffer.toString())
  }
}
