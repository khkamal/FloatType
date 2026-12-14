package com.example.floattype.state

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.floattype.data.HistoryRepository
import com.example.floattype.data.PresetRepository
import com.example.floattype.data.SettingsRepository
import com.example.floattype.data.floatTypeDataStore
import com.example.floattype.engine.FieldCheckResult
import com.example.floattype.engine.InsertionResult
import com.example.floattype.engine.KeywordParser
import com.example.floattype.engine.TextInputAdapter
import com.example.floattype.engine.TypingEngine
import com.example.floattype.model.PermissionSnapshot
import com.example.floattype.model.TypingProgress
import com.example.floattype.model.TypingSettings
import com.example.floattype.service.AutoTypingAccessibilityService
import com.example.floattype.service.FloatingOverlayService
import com.example.floattype.util.PermissionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class TypingSessionCoordinator(private val appContext: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  val settingsRepository = SettingsRepository(appContext.floatTypeDataStore, scope)
  val presetRepository = PresetRepository(appContext.floatTypeDataStore, scope)
  val historyRepository = HistoryRepository(appContext.floatTypeDataStore, scope)

  private val adapter =
    object : TextInputAdapter {
      override fun checkFocusedField(): FieldCheckResult {
        val service =
          AutoTypingAccessibilityService.instance()
            ?: return FieldCheckResult.Unavailable(
              "Accessibility service is disabled. Enable FloatType Auto Typer in Android Settings."
            )
        return service.checkFocusedField()
      }

      override suspend fun appendText(text: String, autoScroll: Boolean): InsertionResult {
        val service =
          AutoTypingAccessibilityService.instance()
            ?: return InsertionResult.Failure(
              "Accessibility service disconnected. Re-enable FloatType Auto Typer.",
              isFieldLost = true,
            )
        return service.appendTextToFocusedField(text, autoScroll)
      }

      override suspend fun performSubmitAction(): Boolean {
        return AutoTypingAccessibilityService.instance()?.performSubmitOnFocusedField() ?: false
      }
    }

  val typingEngine =
    TypingEngine(
      adapter = adapter,
      settingsFlow = settingsRepository.settings,
      scope = scope,
    )

  val progress: StateFlow<TypingProgress> = typingEngine.progress
  val settings: StateFlow<TypingSettings> = settingsRepository.settings
  val editorText: StateFlow<String> = settingsRepository.editorText

  private val _floatingModeEnabled = MutableStateFlow(false)
  val floatingModeEnabled: StateFlow<Boolean> = _floatingModeEnabled.asStateFlow()

  private val _permissionSnapshot =
    MutableStateFlow(PermissionManager.getSnapshot(appContext))
  val permissionSnapshot: StateFlow<PermissionSnapshot> = _permissionSnapshot.asStateFlow()

  init {
    scope.launch {
      settingsRepository.editorText.collectLatest { text ->
        typingEngine.updateRawInput(text)
      }
    }
    scope.launch {
      settingsRepository.settings.collectLatest {
        typingEngine.refreshIdleMetrics()
      }
    }
  }

  fun updateEditorText(text: String) {
    settingsRepository.setEditorText(text)
    typingEngine.updateRawInput(text)
  }

  fun startTyping() {
    settingsRepository.flushEditorText()
    val text = settingsRepository.editorText.value
    val currentSettings = settingsRepository.settings.value
    val parsed = KeywordParser.parse(text, currentSettings.separators, currentSettings.typingMode)
    if (parsed.isNotEmpty()) {
      historyRepository.recordList(text, parsed.size)
    }
    typingEngine.start()
  }

  fun pauseTyping() = typingEngine.pause()

  fun resumeTyping() = typingEngine.resume()

  fun stopTyping() = typingEngine.stop()

  fun refreshPermissionSnapshot() {
    val currentFocusReady = _permissionSnapshot.value.focusedFieldReady
    val currentPkg = _permissionSnapshot.value.focusedPackageName
    val serviceConnected = AutoTypingAccessibilityService.isServiceConnected()
    _permissionSnapshot.value =
      PermissionManager.getSnapshot(
        context = appContext,
        focusedFieldReady = serviceConnected && currentFocusReady,
        focusedPackageName = if (serviceConnected) currentPkg else null,
      )
  }

  fun updateFocusedFieldState(ready: Boolean, packageName: String?) {
    _permissionSnapshot.value =
      PermissionManager.getSnapshot(
        context = appContext,
        focusedFieldReady = ready,
        focusedPackageName = packageName,
      )
  }

  fun setFloatingMode(enabled: Boolean): Boolean {
    if (enabled) {
      if (!PermissionManager.hasOverlayPermission(appContext)) {
        _floatingModeEnabled.value = false
        return false
      }
      val intent = Intent(appContext, FloatingOverlayService::class.java)
      ContextCompat.startForegroundService(appContext, intent)
      _floatingModeEnabled.value = true
      return true
    } else {
      val intent = Intent(appContext, FloatingOverlayService::class.java)
      appContext.stopService(intent)
      _floatingModeEnabled.value = false
      return true
    }
  }

  fun onOverlayServiceStopped() {
    _floatingModeEnabled.value = false
  }
}
