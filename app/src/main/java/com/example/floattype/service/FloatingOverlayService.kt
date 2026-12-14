package com.example.floattype.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.text.TextUtils
import android.text.Editable
import android.text.TextWatcher
import android.text.InputType
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.EditorInfo
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.EditText
import android.widget.ScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.floattype.FloatTypeApplication
import com.example.MainActivity
import com.example.R
import com.example.floattype.model.OverlayAppearance
import com.example.floattype.model.PermissionSnapshot
import com.example.floattype.model.ThemeMode
import com.example.floattype.model.TypingProgress
import com.example.floattype.model.TypingSettings
import com.example.floattype.model.TypingState
import com.example.floattype.state.TypingSessionCoordinator
import com.example.floattype.util.PermissionManager
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class FloatingOverlayService : Service() {

  companion object {
    private const val CHANNEL_ID = "floattype_overlay_channel"
    private const val NOTIFICATION_ID = 4102
    private const val ACTION_STOP_OVERLAY = "com.example.floattype.ACTION_STOP_OVERLAY"
  }

  private lateinit var windowManager: WindowManager
  private lateinit var coordinator: TypingSessionCoordinator
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var rootContainer: FrameLayout? = null
  private var bubbleView: FrameLayout? = null
  private var bubbleCircleBg: GradientDrawable? = null
  private var bubbleLabel: TextView? = null
  private var bubbleStatusDot: View? = null
  private var bubbleDotDrawable: GradientDrawable? = null

  private var panelView: LinearLayout? = null
  private var panelScrollView: ScrollView? = null
  private var panelEditor: EditText? = null
  private var panelBg: GradientDrawable? = null
  private var panelTitleText: TextView? = null
  private var panelStatusChip: TextView? = null
  private var panelStatusDrawable: GradientDrawable? = null
  private var panelKeywordText: TextView? = null
  private var panelKeywordBg: GradientDrawable? = null
  private var panelProgressBar: ProgressBar? = null
  private var panelCountsText: TextView? = null
  private var panelRemainingText: TextView? = null
  private var panelErrorText: TextView? = null
  private var panelPrimaryBtn: Button? = null
  private var panelStopBtn: Button? = null
  private var panelCollapseBtn: TextView? = null
  private var panelCloseBtn: TextView? = null

  private var layoutParams: WindowManager.LayoutParams? = null
  private var isExpanded: Boolean = false
  private var lastAppearance: OverlayAppearance = OverlayAppearance()
  private var lastBubbleDotColor: Int? = null
  private var lastBubbleLabel: String? = null
  private var lastPanelThemeLight: Boolean? = null
  private var lastStatusLabel: String? = null
  private var lastStatusBgColor: Int? = null
  private var lastStatusTextColor: Int? = null
  private var lastKeywordText: String? = null
  private var lastProgressPercent: Int? = null
  private var lastCountsText: String? = null
  private var lastRemainingText: String? = null
  private var lastWarningMessage: String? = null
  private var lastRenderedTypingState: TypingState? = null

  override fun onCreate() {
    super.onCreate()
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    coordinator = (applicationContext as FloatTypeApplication).coordinator

    if (!PermissionManager.hasOverlayPermission(this)) {
      coordinator.onOverlayServiceStopped()
      stopSelf()
      return
    }

    createNotificationChannel()
    startAsForeground()
    buildOverlayViews()
    observeState()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP_OVERLAY) {
      coordinator.setFloatingMode(false)
      stopSelf()
      return START_NOT_STICKY
    }
    return START_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    val params = layoutParams ?: return
    val root = rootContainer ?: return
    clampPositionToScreen(params)
    runCatching { windowManager.updateViewLayout(root, params) }
  }

  override fun onDestroy() {
    serviceScope.cancel()
    rootContainer?.let { view ->
      runCatching { windowManager.removeViewImmediate(view) }
    }
    rootContainer = null
    coordinator.onOverlayServiceStopped()
    super.onDestroy()
  }

  private fun startAsForeground() {
    val notification = buildNotification("Floating auto-typing bubble is active")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun createNotificationChannel() {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        getString(R.string.overlay_notification_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = getString(R.string.overlay_notification_channel_desc)
        setShowBadge(false)
      }
    nm.createNotificationChannel(channel)
  }

  private fun buildNotification(contentText: String): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        1,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val stopIntent =
      PendingIntent.getService(
        this,
        2,
        Intent(this, FloatingOverlayService::class.java).setAction(ACTION_STOP_OVERLAY),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentTitle(getString(R.string.app_full_name))
      .setContentText(contentText)
      .setOngoing(true)
      .setContentIntent(openIntent)
      .addAction(0, "Stop Overlay", stopIntent)
      .build()
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun buildOverlayViews() {
    val settings = coordinator.settings.value
    lastAppearance = settings.overlayAppearance

    val container = FrameLayout(this)

    // 1. Collapsed Floating Bubble
    val bubbleSizePx = dp(lastAppearance.bubbleSizeDp)
    val bubble =
      FrameLayout(this).apply {
        layoutParams = FrameLayout.LayoutParams(bubbleSizePx, bubbleSizePx)
        elevation = dp(8).toFloat()
      }

    val circleBg =
      GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(lastAppearance.bubbleColorHex.toInt())
        setStroke(dp(2), Color.argb(190, 255, 255, 255))
      }
    bubble.background = circleBg
    bubble.alpha = lastAppearance.bubbleOpacity

    val label =
      TextView(this).apply {
        text = "FT"
        setTextColor(Color.WHITE)
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        layoutParams =
          FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
          )
      }
    bubble.addView(label)

    val dotDrawable =
      GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor("#94A3B8"))
        setStroke(dp(2), Color.WHITE)
      }
    val dotSize = dp(13)
    val dotView =
      View(this).apply {
        background = dotDrawable
        layoutParams =
          FrameLayout.LayoutParams(dotSize, dotSize).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = dp(2)
            marginEnd = dp(2)
          }
      }
    bubble.addView(dotView)

    // 2. Expanded Compact Control Panel
    val panelWidthPx = dp(268)
    val panel =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = FrameLayout.LayoutParams(panelWidthPx, FrameLayout.LayoutParams.WRAP_CONTENT)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        elevation = dp(12).toFloat()
        visibility = View.GONE
      }

    val panelBgDrawable =
      GradientDrawable().apply {
        cornerRadius = dp(20).toFloat()
        setColor(Color.parseColor("#EE111827"))
        setStroke(dp(1), Color.parseColor("#33FFFFFF"))
      }
    panel.background = panelBgDrawable

    // Header row (draggable)
    val headerRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          )
      }

    val titleTv =
      TextView(this).apply {
        text = "FloatType"
        setTextColor(Color.WHITE)
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
      }

    val statusChipDrawable =
      GradientDrawable().apply {
        cornerRadius = dp(10).toFloat()
        setColor(Color.parseColor("#334F46E5"))
      }
    val statusChip =
      TextView(this).apply {
        text = "IDLE"
        textSize = 10f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor("#C7D2FE"))
        background = statusChipDrawable
        setPadding(dp(8), dp(3), dp(8), dp(3))
      }

    val collapseBtn =
      TextView(this).apply {
        text = "−"
        textSize = 18f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor("#CBD5E1"))
        gravity = Gravity.CENTER
        setPadding(dp(10), dp(2), dp(8), dp(2))
        setOnClickListener { toggleExpanded(false) }
      }

    val closeBtn =
      TextView(this).apply {
        text = "×"
        textSize = 18f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor("#FDA4AF"))
        gravity = Gravity.CENTER
        setPadding(dp(6), dp(2), dp(4), dp(2))
        setOnClickListener {
          coordinator.setFloatingMode(false)
          stopSelf()
        }
      }

    headerRow.addView(titleTv)
    headerRow.addView(statusChip)
    headerRow.addView(collapseBtn)
    headerRow.addView(closeBtn)
    panel.addView(headerRow)

    // Current keyword preview box
    val keywordBg =
      GradientDrawable().apply {
        cornerRadius = dp(12).toFloat()
        setColor(Color.parseColor("#1AFFFFFF"))
      }
    val keywordContainer =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = keywordBg
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            topMargin = dp(8)
          }
      }

    val keywordCaption =
      TextView(this).apply {
        text = "Current Keyword"
        textSize = 10f
        setTextColor(Color.parseColor("#94A3B8"))
      }
    val keywordTv =
      TextView(this).apply {
        text = "—"
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            topMargin = dp(2)
          }
      }
    keywordContainer.addView(keywordCaption)
    keywordContainer.addView(keywordTv)
    panel.addView(keywordContainer)

    // Editable shared input: the floating panel edits the same text used by the typing engine.
    val editorLabel = TextView(this).apply {
      text = "Typing Text"
      textSize = 11f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor("#CBD5E1"))
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
      ).apply { topMargin = dp(10) }
    }
    panel.addView(editorLabel)

    val editor = EditText(this).apply {
      setText(coordinator.editorText.value)
      setTextColor(Color.WHITE)
      setHintTextColor(Color.parseColor("#94A3B8"))
      hint = "Type or paste keywords here…"
      textSize = 14f
      gravity = Gravity.TOP or Gravity.START
      inputType = InputType.TYPE_CLASS_TEXT or
        InputType.TYPE_TEXT_FLAG_MULTI_LINE or
        InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
      imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
      minLines = 3
      maxLines = 5
      setPadding(dp(10), dp(9), dp(10), dp(9))
      background = GradientDrawable().apply {
        cornerRadius = dp(10).toFloat()
        setColor(Color.parseColor("#1AFFFFFF"))
        setStroke(dp(1), Color.parseColor("#475569"))
      }
      isFocusable = true
      isFocusableInTouchMode = true
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        dp(112),
      ).apply { topMargin = dp(5) }
      addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
          val value = s?.toString().orEmpty()
          if (value != coordinator.editorText.value) coordinator.updateEditorText(value)
        }
        override fun afterTextChanged(s: Editable?) = Unit
      })
    }
    panel.addView(editor)

    val editorActions = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.END or Gravity.CENTER_VERTICAL
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
      ).apply { topMargin = dp(5) }
    }
    val pasteBtn = Button(this).apply {
      text = "PASTE"
      textSize = 11f
      minHeight = dp(34)
      setPadding(dp(12), 0, dp(12), 0)
      setOnClickListener {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip: ClipData? = clipboard?.primaryClip
        val pasted = clip?.takeIf { it.itemCount > 0 }
          ?.getItemAt(0)?.coerceToText(this@FloatingOverlayService)?.toString()
        if (!pasted.isNullOrEmpty()) {
          val start = editor.selectionStart.coerceIn(0, editor.text.length)
          val end = editor.selectionEnd.coerceIn(0, editor.text.length)
          editor.text.replace(minOf(start, end), maxOf(start, end), pasted)
          editor.requestFocus()
          val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
          imm.showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT)
        }
      }
    }
    val clearBtn = Button(this).apply {
      text = "CLEAR"
      textSize = 11f
      minHeight = dp(34)
      setPadding(dp(12), 0, dp(12), 0)
      setOnClickListener { editor.text.clear() }
    }
    editorActions.addView(pasteBtn)
    editorActions.addView(clearBtn)
    panel.addView(editorActions)

    // Progress bar + counts
    val progressBar =
      ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 100
        progress = 0
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(6),
          ).apply {
            topMargin = dp(10)
          }
      }
    panel.addView(progressBar)

    val countsRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            topMargin = dp(4)
          }
      }
    val countsTv =
      TextView(this).apply {
        text = "0 / 0"
        textSize = 11f
        setTextColor(Color.parseColor("#E2E8F0"))
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
      }
    val remainingTv =
      TextView(this).apply {
        text = "Left: 0"
        textSize = 11f
        setTextColor(Color.parseColor("#94A3B8"))
      }
    countsRow.addView(countsTv)
    countsRow.addView(remainingTv)
    panel.addView(countsRow)

    // Error / Warning message
    val errorTv =
      TextView(this).apply {
        text = ""
        textSize = 11f
        setTextColor(Color.parseColor("#FECACA"))
        setPadding(dp(8), dp(6), dp(8), dp(6))
        background =
          GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(Color.parseColor("#44EF4444"))
          }
        visibility = View.GONE
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            topMargin = dp(6)
          }
        setOnClickListener {
          if (!PermissionManager.isAccessibilityServiceEnabled(this@FloatingOverlayService)) {
            startActivity(PermissionManager.buildAccessibilitySettingsIntent())
          } else {
            startActivity(
              Intent(this@FloatingOverlayService, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
          }
        }
      }
    panel.addView(errorTv)

    // Buttons row: RUN/PAUSE/RESUME + STOP
    val btnRow =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            topMargin = dp(10)
          }
      }

    val primaryBtn =
      Button(this).apply {
        text = "RUN"
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        isAllCaps = true
        background =
          GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor("#10B981"))
          }
        layoutParams =
          LinearLayout.LayoutParams(0, dp(38), 1.4f).apply {
            marginEnd = dp(8)
          }
        setOnClickListener { handlePrimaryAction() }
      }

    val stopBtn =
      Button(this).apply {
        text = "STOP"
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        isAllCaps = true
        background =
          GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor("#475569"))
          }
        layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
        setOnClickListener { coordinator.stopTyping() }
      }

    btnRow.addView(primaryBtn)
    btnRow.addView(stopBtn)
    panel.addView(btnRow)

    val panelScroll = ScrollView(this).apply {
      isFillViewport = false
      isSmoothScrollingEnabled = true
      overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
      visibility = View.GONE
      layoutParams = FrameLayout.LayoutParams(
        panelWidthPx,
        minOf(dp(440), (resources.displayMetrics.heightPixels - dp(100)).coerceAtLeast(dp(220))),
      )
      addView(panel)
    }

    container.addView(bubble)
    container.addView(panelScroll)

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = lastAppearance.lastX
        y = lastAppearance.lastY
      }
    clampPositionToScreen(params)

    // Attach drag & click touch handlers
    attachDragTouchListener(bubble, params, container, onTap = { toggleExpanded(true) })
    attachDragTouchListener(headerRow, params, container, onTap = null)

    windowManager.addView(container, params)

    rootContainer = container
    bubbleView = bubble
    bubbleCircleBg = circleBg
    bubbleLabel = label
    bubbleStatusDot = dotView
    bubbleDotDrawable = dotDrawable
    panelView = panel
    panelScrollView = panelScroll
    panelEditor = editor
    panelBg = panelBgDrawable
    panelTitleText = titleTv
    panelStatusChip = statusChip
    panelStatusDrawable = statusChipDrawable
    panelKeywordText = keywordTv
    panelKeywordBg = keywordBg
    panelProgressBar = progressBar
    panelCountsText = countsTv
    panelRemainingText = remainingTv
    panelErrorText = errorTv
    panelPrimaryBtn = primaryBtn
    panelStopBtn = stopBtn
    panelCollapseBtn = collapseBtn
    panelCloseBtn = closeBtn
    layoutParams = params
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun attachDragTouchListener(
    target: View,
    params: WindowManager.LayoutParams,
    root: View,
    onTap: (() -> Unit)?,
  ) {
    var startX = 0
    var startY = 0
    var touchStartX = 0f
    var touchStartY = 0f
    var moved = false

    target.setOnTouchListener { _, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          startX = params.x
          startY = params.y
          touchStartX = event.rawX
          touchStartY = event.rawY
          moved = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = (event.rawX - touchStartX).toInt()
          val dy = (event.rawY - touchStartY).toInt()
          if (abs(dx) > 10 || abs(dy) > 10) {
            moved = true
          }
          params.x = startX + dx
          params.y = startY + dy
          clampPositionToScreen(params)
          runCatching { windowManager.updateViewLayout(root, params) }
          true
        }
        MotionEvent.ACTION_UP -> {
          if (!moved && onTap != null) {
            onTap()
          } else if (moved) {
            coordinator.settingsRepository.saveOverlayPosition(params.x, params.y)
          }
          true
        }
        else -> false
      }
    }
  }

  private fun toggleExpanded(expand: Boolean) {
    isExpanded = expand
    bubbleView?.visibility = if (expand) View.GONE else View.VISIBLE
    panelView?.visibility = if (expand) View.VISIBLE else View.GONE
    panelScrollView?.visibility = if (expand) View.VISIBLE else View.GONE
    val params = layoutParams ?: return
    params.flags = if (expand) {
      WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    } else {
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    }
    params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
      if (expand) WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
      else WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
    if (!expand) {
      (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
        ?.hideSoftInputFromWindow(rootContainer?.windowToken, 0)
      rootContainer?.clearFocus()
    } else {
      panelEditor?.post { panelEditor?.requestFocus() }
    }
    val root = rootContainer ?: return
    root.post {
      clampPositionToScreen(params)
      runCatching { windowManager.updateViewLayout(root, params) }
    }
  }

  private fun handlePrimaryAction() {
    when (coordinator.progress.value.state) {
      TypingState.IDLE,
      TypingState.COMPLETED -> coordinator.startTyping()
      TypingState.RUNNING,
      TypingState.COUNTDOWN -> coordinator.pauseTyping()
      TypingState.PAUSED,
      TypingState.ERROR_PAUSED -> coordinator.resumeTyping()
    }
  }

  private fun observeState() {
    serviceScope.launch {
      combine(
        coordinator.progress,
        coordinator.settings,
        coordinator.permissionSnapshot,
      ) { progress, settings, permissions ->
        Triple(progress, settings, permissions)
      }.collectLatest { (progress, settings, permissions) ->
        renderOverlay(progress, settings, permissions)
      }
    }
  }

  private fun renderOverlay(
    progress: TypingProgress,
    settings: TypingSettings,
    permissions: PermissionSnapshot,
  ) {
    val appearance = settings.overlayAppearance
    val bubble = bubbleView
    if (bubble != null && appearance != lastAppearance) {
      val sizePx = dp(appearance.bubbleSizeDp)
      bubble.layoutParams = bubble.layoutParams.apply {
        width = sizePx
        height = sizePx
      }
      bubble.alpha = appearance.bubbleOpacity
      bubbleCircleBg?.setColor(appearance.bubbleColorHex.toInt())
      lastAppearance = appearance
    }

    // Bubble status dot color & label
    val dotColor =
      when (progress.state) {
        TypingState.RUNNING,
        TypingState.COUNTDOWN -> Color.parseColor("#22C55E")
        TypingState.PAUSED -> Color.parseColor("#F59E0B")
        TypingState.ERROR_PAUSED -> Color.parseColor("#EF4444")
        TypingState.COMPLETED -> Color.parseColor("#38BDF8")
        TypingState.IDLE -> Color.parseColor("#94A3B8")
      }
    if (lastBubbleDotColor != dotColor) {
      bubbleDotDrawable?.setColor(dotColor)
      lastBubbleDotColor = dotColor
    }
    val bubbleText = when (progress.state) {
      TypingState.COUNTDOWN -> "${((progress.countdownRemainingMs + 999) / 1000).coerceAtLeast(1)}s"
      TypingState.RUNNING -> "${progress.completedKeywords}/${progress.totalKeywords}"
      else -> "FT"
    }
    if (lastBubbleLabel != bubbleText) {
      bubbleLabel?.text = bubbleText
      lastBubbleLabel = bubbleText
    }

    // Panel theme adjustment
    val isLight =
      when (settings.themeMode) {
        ThemeMode.LIGHT -> true
        ThemeMode.DARK -> false
        ThemeMode.SYSTEM ->
          (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) !=
            Configuration.UI_MODE_NIGHT_YES
      }
    if (lastPanelThemeLight != isLight) {
      if (isLight) {
        panelBg?.setColor(Color.parseColor("#F5FFFFFF"))
        panelBg?.setStroke(dp(1), Color.parseColor("#CBD5E1"))
        panelKeywordBg?.setColor(Color.parseColor("#0F0F172A"))
        panelTitleText?.setTextColor(Color.parseColor("#0F172A"))
        panelKeywordText?.setTextColor(Color.parseColor("#0F172A"))
        panelCountsText?.setTextColor(Color.parseColor("#334155"))
        panelRemainingText?.setTextColor(Color.parseColor("#64748B"))
        panelCollapseBtn?.setTextColor(Color.parseColor("#475569"))
      } else {
        panelBg?.setColor(Color.parseColor("#F0111827"))
        panelBg?.setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        panelKeywordBg?.setColor(Color.parseColor("#1AFFFFFF"))
        panelTitleText?.setTextColor(Color.WHITE)
        panelKeywordText?.setTextColor(Color.WHITE)
        panelCountsText?.setTextColor(Color.parseColor("#E2E8F0"))
        panelRemainingText?.setTextColor(Color.parseColor("#94A3B8"))
        panelCollapseBtn?.setTextColor(Color.parseColor("#CBD5E1"))
      }
      lastPanelThemeLight = isLight
    }

    // Status chip
    val (statusLabel, chipBgColor, chipTextColor) =
      when (progress.state) {
        TypingState.IDLE -> Triple("READY", "#334F46E5", "#818CF8")
        TypingState.COUNTDOWN -> Triple("STARTING", "#330EA5E9", "#38BDF8")
        TypingState.RUNNING -> Triple("TYPING", "#3310B981", "#34D399")
        TypingState.PAUSED -> Triple("PAUSED", "#33F59E0B", "#FBBF24")
        TypingState.ERROR_PAUSED -> Triple("ATTENTION", "#33EF4444", "#F87171")
        TypingState.COMPLETED -> Triple("DONE", "#3306B6D4", "#22D3EE")
      }
    if (lastStatusLabel != statusLabel) {
      panelStatusChip?.text = statusLabel
      lastStatusLabel = statusLabel
    }
    val chipBg = Color.parseColor(chipBgColor)
    if (lastStatusBgColor != chipBg) {
      panelStatusDrawable?.setColor(chipBg)
      lastStatusBgColor = chipBg
    }
    val chipText = Color.parseColor(chipTextColor)
    if (lastStatusTextColor != chipText) {
      panelStatusChip?.setTextColor(chipText)
      lastStatusTextColor = chipText
    }

    // Keyword & counts
    val keywordText = progress.currentKeyword.ifEmpty { "No keyword queued" }
    if (lastKeywordText != keywordText) {
      panelKeywordText?.text = keywordText
      lastKeywordText = keywordText
    }
    val pct =
      if (progress.totalKeywords > 0) {
        ((progress.completedKeywords * 100f) / progress.totalKeywords).toInt().coerceIn(0, 100)
      } else {
        0
      }
    if (lastProgressPercent != pct) {
      panelProgressBar?.progress = pct
      lastProgressPercent = pct
    }
    val repeatBadge =
      if (progress.totalRepeatIterations > 1) {
        " • R${progress.currentRepeatIteration}/${progress.totalRepeatIterations}"
      } else {
        ""
      }
    val countsText = "${progress.completedKeywords} / ${progress.totalKeywords}$repeatBadge"
    if (lastCountsText != countsText) {
      panelCountsText?.text = countsText
      lastCountsText = countsText
    }
    val remainingText = "Left: ${progress.remainingKeywords}"
    if (lastRemainingText != remainingText) {
      panelRemainingText?.text = remainingText
      lastRemainingText = remainingText
    }

    // Error / accessibility warning
    val warningMessage =
      when {
        !permissions.accessibilityEnabled ->
          "Accessibility OFF — tap here to enable FloatType Auto Typer"
        progress.errorMessage != null -> progress.errorMessage
        else -> null
      }
    if (lastWarningMessage != warningMessage) {
      if (warningMessage != null) {
        panelErrorText?.visibility = View.VISIBLE
        panelErrorText?.text = warningMessage
      } else {
        panelErrorText?.visibility = View.GONE
      }
      lastWarningMessage = warningMessage
    }

    // Buttons only need updates when the typing state changes.
    val primaryBtn = panelPrimaryBtn
    val stopBtn = panelStopBtn
    if (primaryBtn != null && stopBtn != null && lastRenderedTypingState != progress.state) {
      when (progress.state) {
        TypingState.IDLE,
        TypingState.COMPLETED -> {
          primaryBtn.text = "RUN"
          (primaryBtn.background as? GradientDrawable)?.setColor(Color.parseColor("#10B981"))
          stopBtn.isEnabled = false
          stopBtn.alpha = 0.45f
        }
        TypingState.RUNNING,
        TypingState.COUNTDOWN -> {
          primaryBtn.text = "PAUSE"
          (primaryBtn.background as? GradientDrawable)?.setColor(Color.parseColor("#F59E0B"))
          stopBtn.isEnabled = true
          stopBtn.alpha = 1f
        }
        TypingState.PAUSED,
        TypingState.ERROR_PAUSED -> {
          primaryBtn.text = "RESUME"
          (primaryBtn.background as? GradientDrawable)?.setColor(Color.parseColor("#3B82F6"))
          stopBtn.isEnabled = true
          stopBtn.alpha = 1f
        }
      }
      lastRenderedTypingState = progress.state
    }
  }

  private fun clampPositionToScreen(params: WindowManager.LayoutParams) {
    val metrics = DisplayMetrics()
    @Suppress("DEPRECATION")
    windowManager.defaultDisplay?.getMetrics(metrics)
    val screenW = metrics.widthPixels.coerceAtLeast(dp(320))
    val screenH = metrics.heightPixels.coerceAtLeast(dp(480))
    val rootW =
      (rootContainer?.width ?: 0).takeIf { it > 0 }
        ?: if (isExpanded) dp(268) else dp(lastAppearance.bubbleSizeDp)
    val rootH =
      (rootContainer?.height ?: 0).takeIf { it > 0 }
        ?: if (isExpanded) dp(240) else dp(lastAppearance.bubbleSizeDp)

    params.x = params.x.coerceIn(0, (screenW - rootW).coerceAtLeast(0))
    params.y = params.y.coerceIn(dp(24), (screenH - rootH - dp(24)).coerceAtLeast(dp(24)))
  }

  private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
