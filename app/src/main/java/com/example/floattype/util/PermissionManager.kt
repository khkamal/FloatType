package com.example.floattype.util

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import com.example.floattype.model.PermissionSnapshot
import com.example.floattype.service.AutoTypingAccessibilityService

object PermissionManager {

  fun hasOverlayPermission(context: Context): Boolean {
    return Settings.canDrawOverlays(context)
  }

  fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expectedComponent = ComponentName(context, AutoTypingAccessibilityService::class.java)

    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    if (am != null) {
      val enabledServices =
        am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
      val matchedInManager =
        enabledServices.any { info ->
          val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
          ComponentName(serviceInfo.packageName, serviceInfo.name) == expectedComponent
        }
      if (matchedInManager) return true
    }

    val enabledSetting =
      Settings.Secure.getInt(
        context.contentResolver,
        Settings.Secure.ACCESSIBILITY_ENABLED,
        0,
      )
    if (enabledSetting != 1) return false

    val enabledServicesStr =
      Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      ) ?: return false

    val flatName = expectedComponent.flattenToString()
    val shortName = expectedComponent.flattenToShortString()
    return enabledServicesStr
      .split(':')
      .any { it.equals(flatName, ignoreCase = true) || it.equals(shortName, ignoreCase = true) }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun getSnapshot(
    context: Context,
    focusedFieldReady: Boolean = false,
    focusedPackageName: String? = null,
  ): PermissionSnapshot {
    return PermissionSnapshot(
      overlayGranted = hasOverlayPermission(context),
      accessibilityEnabled = isAccessibilityServiceEnabled(context) && AutoTypingAccessibilityService.isServiceConnected(),
      notificationGranted = hasNotificationPermission(context),
      focusedFieldReady = focusedFieldReady,
      focusedPackageName = focusedPackageName,
    )
  }

  fun buildOverlaySettingsIntent(context: Context): Intent {
    return Intent(
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
      Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }

  fun buildAccessibilitySettingsIntent(): Intent {
    return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }

  fun buildAppInfoIntent(context: Context): Intent {
    return Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
}
