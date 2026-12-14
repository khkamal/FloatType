package com.example.floattype.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.example.floattype.FloatTypeApplication
import com.example.floattype.engine.FieldCheckResult
import com.example.floattype.engine.InsertionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AutoTypingAccessibilityService : AccessibilityService() {

  companion object {
    @Volatile
    private var activeInstance: AutoTypingAccessibilityService? = null

    fun instance(): AutoTypingAccessibilityService? = activeInstance

    fun isServiceConnected(): Boolean = activeInstance != null
  }

  private var lastKnownEditableNode: AccessibilityNodeInfo? = null
  private var lastFocusReady: Boolean? = null
  private var lastFocusPackage: String? = null

  override fun onServiceConnected() {
    super.onServiceConnected()
    activeInstance = this
    coordinatorOrNull()?.refreshPermissionSnapshot()
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    when (event.eventType) {
      AccessibilityEvent.TYPE_VIEW_FOCUSED,
      AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
        val coordinator = coordinatorOrNull()
        val node = findFocusedEditableNode()
        if (node != null) {
          lastKnownEditableNode = node
          publishFocusState(ready = true, packageName = node.packageName?.toString(), coordinator = coordinator)
        } else {
          // System/overlay focus changes do not necessarily mean the target input was lost.
          val pkg = event.packageName?.toString()
          if (pkg != "com.android.systemui" && pkg != packageName) {
            lastKnownEditableNode = null
            publishFocusState(ready = false, packageName = pkg, coordinator = coordinator)
            coordinator?.typingEngine?.onExternalFocusLost(
              "Focused text input was lost or target app changed. Tap the text field and press Resume."
            )
          }
        }
      }
    }
  }

  override fun onInterrupt() {
    coordinatorOrNull()?.typingEngine?.onExternalFocusLost(
      "Accessibility service was interrupted. Please tap Resume."
    )
  }

  override fun onDestroy() {
    activeInstance = null
    lastKnownEditableNode = null
    coordinatorOrNull()?.let { coordinator ->
      coordinator.typingEngine.onExternalFocusLost(
        "Accessibility service disconnected. Re-enable FloatType Auto Typer in Settings."
      )
      coordinator.refreshPermissionSnapshot()
    }
    super.onDestroy()
  }

  fun checkFocusedField(): FieldCheckResult {
    if (!isDeviceInteractiveAndUnlocked()) {
      return FieldCheckResult.Unavailable(
        "Device screen is off or locked. Unlock device and focus a text field."
      )
    }
    val node = findFocusedEditableNode()
    if (node == null) {
      return FieldCheckResult.Unavailable(
        "No focused editable text field found. Tap inside a text box (e.g. YouTube search or tags) first."
      )
    }
    return FieldCheckResult.Ready(
      packageName = node.packageName?.toString(),
      currentText = extractExistingText(node),
    )
  }

  suspend fun appendTextToFocusedField(textToAppend: String, autoScroll: Boolean): InsertionResult =
    withContext(Dispatchers.Main) {
      if (!isDeviceInteractiveAndUnlocked()) {
        return@withContext InsertionResult.Failure(
          "Device screen locked or asleep. Typing paused.",
          isFieldLost = true,
        )
      }

      val node = findFocusedEditableNode()
        ?: return@withContext InsertionResult.Failure(
          "No active text input field. Focus a field and press Resume.",
          isFieldLost = true,
        )

      if (autoScroll) {
        node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
      }

      val currentText = extractExistingText(node)
      val rawSelStart = node.textSelectionStart
      val rawSelEnd = node.textSelectionEnd
      val hasValidSelection =
        rawSelStart in 0..currentText.length &&
          rawSelEnd in 0..currentText.length

      val start = if (hasValidSelection) minOf(rawSelStart, rawSelEnd) else currentText.length
      val end = if (hasValidSelection) maxOf(rawSelStart, rawSelEnd) else currentText.length

      val newText =
        buildString(currentText.length + textToAppend.length) {
          append(currentText, 0, start)
          append(textToAppend)
          append(currentText, end, currentText.length)
        }
      val newCursor = start + textToAppend.length

      val supportsSetText =
        node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_TEXT } || node.isEditable

      var succeeded = false
      if (supportsSetText) {
        val args = Bundle().apply {
          putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, newText)
        }
        succeeded = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (succeeded) {
          val selArgs = Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, newCursor)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, newCursor)
          }
          node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs)
        }
      }

      // Fallback for custom WebViews / hybrid inputs that reject ACTION_SET_TEXT
      if (!succeeded && node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_PASTE }) {
        succeeded = pasteViaClipboardFallback(node, textToAppend)
      }

      if (succeeded) {
        lastKnownEditableNode = node
        InsertionResult.Success(targetPackageName = node.packageName?.toString())
      } else {
        InsertionResult.Failure(
          "This field rejected text input or lost focus. Tap the field and press Resume.",
          isFieldLost = true,
        )
      }
    }

  suspend fun performSubmitOnFocusedField(): Boolean =
    withContext(Dispatchers.Main) {
      val node = findFocusedEditableNode() ?: return@withContext false
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
      } else {
        false
      }
    }

  private fun pasteViaClipboardFallback(node: AccessibilityNodeInfo, text: String): Boolean {
    return try {
      val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
      val previousClip = clipboard.primaryClip
      clipboard.setPrimaryClip(ClipData.newPlainText("FloatType", text))
      val pasted = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
      if (previousClip != null) {
        clipboard.setPrimaryClip(previousClip)
      }
      pasted
    } catch (_: Exception) {
      false
    }
  }

  private fun findFocusedEditableNode(): AccessibilityNodeInfo? {
    // Reuse the cached focused node first to avoid walking every accessibility window per character.
    val cached = lastKnownEditableNode
    if (cached != null && isValidEditableNode(cached) && cached.isFocused) return cached

    val activeRoot = rootInActiveWindow
    val activeFocus = activeRoot?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
    if (isValidEditableNode(activeFocus)) return activeFocus

    val allWindows = windows ?: emptyList()
    for (window in allWindows) {
      if (window.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue
      val root = window.root ?: continue
      val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
      if (isValidEditableNode(focused)) return focused
    }
    return null
  }

  private fun publishFocusState(
    ready: Boolean,
    packageName: String?,
    coordinator: com.example.floattype.state.TypingSessionCoordinator?,
  ) {
    if (lastFocusReady == ready && lastFocusPackage == packageName) return
    lastFocusReady = ready
    lastFocusPackage = packageName
    coordinator?.updateFocusedFieldState(ready = ready, packageName = packageName)
  }

  private fun isValidEditableNode(node: AccessibilityNodeInfo?): Boolean {
    if (node == null) return false
    if (!node.refresh()) return false
    if (!node.isEnabled || !node.isVisibleToUser) return false
    val supportsSetOrPaste =
      node.actionList.any {
        it.id == AccessibilityNodeInfo.ACTION_SET_TEXT || it.id == AccessibilityNodeInfo.ACTION_PASTE
      }
    return node.isEditable || supportsSetOrPaste
  }

  private fun extractExistingText(node: AccessibilityNodeInfo): String {
    // minSdk is 26, where isShowingHintText accurately distinguishes placeholder hints from real input
    if (node.isShowingHintText) return ""
    return node.text?.toString() ?: ""
  }

  private fun isDeviceInteractiveAndUnlocked(): Boolean {
    val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
    val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val interactive = powerManager?.isInteractive ?: true
    val locked = keyguardManager?.isKeyguardLocked ?: false
    return interactive && !locked
  }

  private fun coordinatorOrNull() =
    (applicationContext as? FloatTypeApplication)?.coordinator
}
