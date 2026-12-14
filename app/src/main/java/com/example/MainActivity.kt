package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.floattype.model.AppLanguage
import com.example.floattype.ui.KeywordEditorScreen
import com.example.floattype.ui.MainViewModel
import com.example.floattype.ui.OnboardingScreen
import com.example.floattype.ui.PresetsHistoryScreen
import com.example.floattype.ui.SettingsScreen
import com.example.floattype.ui.components.TopAppHeader
import com.example.floattype.ui.stringsFor
import com.example.floattype.util.PermissionManager
import com.example.ui.theme.FloatTypeTheme
import kotlinx.coroutines.launch

private enum class MainTab {
  EDITOR,
  SETTINGS,
  PRESETS,
  PERMISSIONS,
}

class MainActivity : ComponentActivity() {
  private val viewModel: MainViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      FloatTypeRoot(viewModel = viewModel)
    }
  }
}

@Composable
private fun FloatTypeRoot(viewModel: MainViewModel) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val editorText by viewModel.editorText.collectAsStateWithLifecycle()
  val progress by viewModel.progress.collectAsStateWithLifecycle()
  val presets by viewModel.presets.collectAsStateWithLifecycle()
  val history by viewModel.history.collectAsStateWithLifecycle()
  val floatingModeEnabled by viewModel.floatingModeEnabled.collectAsStateWithLifecycle()
  val permissions by viewModel.permissionSnapshot.collectAsStateWithLifecycle()
  val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()

  val strings = remember(settings.language) { stringsFor(settings.language) }
  var selectedTab by rememberSaveable { mutableStateOf(MainTab.EDITOR) }
  var showOnboardingOverlay by rememberSaveable { mutableStateOf(false) }

  // Refresh permissions whenever user returns from Android Settings
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
      onResult = { viewModel.refreshPermissions() },
    )

  FloatTypeTheme(themeMode = settings.themeMode) {
    val isFirstRunOnboarding = !onboardingCompleted || showOnboardingOverlay

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppHeader(
          strings = strings,
          permissions = permissions,
          floatingModeEnabled = floatingModeEnabled,
          themeMode = settings.themeMode,
          language = settings.language,
          onToggleFloatingMode = { enable ->
            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.notificationGranted) {
              notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            val ok = viewModel.toggleFloatingMode(enable)
            if (!ok && enable) {
              selectedTab = MainTab.PERMISSIONS
              scope.launch {
                snackbarHostState.showSnackbar("Grant 'Display over other apps' permission to enable Floating Mode.")
              }
            }
          },
          onAccessibilityStatusClick = {
            if (!permissions.accessibilityEnabled) {
              selectedTab = MainTab.PERMISSIONS
              context.startActivity(PermissionManager.buildAccessibilitySettingsIntent())
            } else {
              selectedTab = MainTab.PERMISSIONS
            }
          },
          onCycleTheme = { viewModel.cycleThemeMode() },
          onToggleLanguage = {
            val nextLang =
              if (settings.language == AppLanguage.ENGLISH) AppLanguage.BENGALI
              else AppLanguage.ENGLISH
            viewModel.updateSettings { it.copy(language = nextLang) }
          },
        )
      },
      bottomBar = {
        if (!isFirstRunOnboarding) {
          NavigationBar {
            NavigationBarItem(
              selected = selectedTab == MainTab.EDITOR,
              onClick = { selectedTab = MainTab.EDITOR },
              icon = { Icon(Icons.Rounded.EditNote, contentDescription = strings.tabEditor) },
              label = { Text(strings.tabEditor) },
            )
            NavigationBarItem(
              selected = selectedTab == MainTab.SETTINGS,
              onClick = { selectedTab = MainTab.SETTINGS },
              icon = { Icon(Icons.Rounded.Tune, contentDescription = strings.tabSettings) },
              label = { Text(strings.tabSettings) },
            )
            NavigationBarItem(
              selected = selectedTab == MainTab.PRESETS,
              onClick = { selectedTab = MainTab.PRESETS },
              icon = { Icon(Icons.Rounded.Bookmarks, contentDescription = strings.tabPresets) },
              label = { Text(strings.tabPresets) },
            )
            NavigationBarItem(
              selected = selectedTab == MainTab.PERMISSIONS,
              onClick = { selectedTab = MainTab.PERMISSIONS },
              icon = { Icon(Icons.Rounded.Security, contentDescription = strings.tabPermissions) },
              label = { Text(strings.tabPermissions) },
            )
          }
        }
      },
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (isFirstRunOnboarding) {
          OnboardingScreen(
            permissions = permissions,
            showContinueButton = true,
            onOpenOverlaySettings = {
              context.startActivity(PermissionManager.buildOverlaySettingsIntent(context))
            },
            onOpenAccessibilitySettings = {
              context.startActivity(PermissionManager.buildAccessibilitySettingsIntent())
            },
            onOpenAppInfo = {
              context.startActivity(PermissionManager.buildAppInfoIntent(context))
            },
            onRequestNotificationPermission = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              }
            },
            onRefreshStatus = { viewModel.refreshPermissions() },
            onContinueToApp = {
              viewModel.completeOnboarding()
              showOnboardingOverlay = false
            },
          )
        } else {
          when (selectedTab) {
            MainTab.EDITOR ->
              KeywordEditorScreen(
                strings = strings,
                editorText = editorText,
                settings = settings,
                progress = progress,
                permissions = permissions,
                onEditorTextChange = viewModel::updateEditorText,
                onPasteClick = {
                  val pasted = viewModel.pasteFromClipboard()
                  if (!pasted) {
                    scope.launch { snackbarHostState.showSnackbar("Clipboard is empty.") }
                  }
                },
                onClearClick = viewModel::clearEditorText,
                onSampleClick = viewModel::insertSampleKeywords,
                onSavePreset = { name ->
                  viewModel.savePreset(name)
                  scope.launch { snackbarHostState.showSnackbar("Preset saved.") }
                },
                onStartTyping = viewModel::startTyping,
                onPauseTyping = viewModel::pauseTyping,
                onResumeTyping = viewModel::resumeTyping,
                onStopTyping = viewModel::stopTyping,
                onOpenPermissions = { selectedTab = MainTab.PERMISSIONS },
              )

            MainTab.SETTINGS ->
              SettingsScreen(
                settings = settings,
                onUpdateSettings = viewModel::updateSettings,
              )

            MainTab.PRESETS ->
              PresetsHistoryScreen(
                presets = presets,
                history = history,
                onSaveCurrentPreset = { name ->
                  viewModel.savePreset(name)
                  scope.launch { snackbarHostState.showSnackbar("Preset saved.") }
                },
                onLoadPreset = { preset ->
                  viewModel.loadPreset(preset)
                  scope.launch { snackbarHostState.showSnackbar("Loaded preset '${preset.name}'.") }
                },
                onRenamePreset = viewModel::renamePreset,
                onDeletePreset = viewModel::deletePreset,
                onLoadHistory = { entry ->
                  viewModel.loadHistoryEntry(entry)
                  selectedTab = MainTab.EDITOR
                  scope.launch { snackbarHostState.showSnackbar("Loaded ${entry.keywordCount} keywords into Editor.") }
                },
                onDeleteHistoryEntry = viewModel::deleteHistoryEntry,
                onClearHistory = viewModel::clearHistory,
              )

            MainTab.PERMISSIONS ->
              OnboardingScreen(
                permissions = permissions,
                showContinueButton = false,
                onOpenOverlaySettings = {
                  context.startActivity(PermissionManager.buildOverlaySettingsIntent(context))
                },
                onOpenAccessibilitySettings = {
                  context.startActivity(PermissionManager.buildAccessibilitySettingsIntent())
                },
                onOpenAppInfo = {
                  context.startActivity(PermissionManager.buildAppInfoIntent(context))
                },
                onRequestNotificationPermission = {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                },
                onRefreshStatus = { viewModel.refreshPermissions() },
                onContinueToApp = {},
              )
          }
        }
      }
    }
  }
}
