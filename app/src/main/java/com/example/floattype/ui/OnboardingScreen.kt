package com.example.floattype.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.floattype.model.PermissionSnapshot
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess

@Composable
fun OnboardingScreen(
  permissions: PermissionSnapshot,
  showContinueButton: Boolean,
  onOpenOverlaySettings: () -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenAppInfo: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onRefreshStatus: () -> Unit,
  onContinueToApp: () -> Unit,
) {
  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Privacy & Overview Header
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Security,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Permissions & Setup Guide",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text =
            "FloatType runs 100% locally on your device with no internet access, no servers, and no data collection. Grant the two permissions below to enable floating auto-typing.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // 1. Display Over Other Apps
    PermissionGuideCard(
      icon = Icons.Rounded.Layers,
      title = "1. Display Over Other Apps",
      granted = permissions.overlayGranted,
      whyNeeded =
        "Allows FloatType to show the draggable floating bubble and Run/Pause/Stop panel above apps like YouTube, Chrome, or Notes.",
      howToToggle =
        "Enable: Tap 'Open Overlay Settings' below and turn ON 'Allow display over other apps' for FloatType.\nDisable: Turn the Floating switch OFF in FloatType, or revoke the toggle in Android Settings.",
      actionLabel = if (permissions.overlayGranted) "Manage Overlay Permission" else "Open Overlay Settings",
      onAction = onOpenOverlaySettings,
    )

    // 2. Accessibility Service
    PermissionGuideCard(
      icon = Icons.Rounded.AccessibilityNew,
      title = "2. Accessibility Service (FloatType Auto Typer)",
      granted = permissions.accessibilityEnabled,
      whyNeeded =
        "Allows FloatType to detect the currently focused text box and insert your prepared keywords safely without root or ADB.",
      howToToggle =
        "Enable: Open Accessibility Settings → Installed / Downloaded apps → FloatType Auto Typer → Turn ON.\nDisable: Toggle OFF the service in Android Accessibility Settings at any time.",
      actionLabel =
        if (permissions.accessibilityEnabled) "Manage Accessibility Service"
        else "Open Accessibility Settings",
      onAction = onOpenAccessibilitySettings,
      extraContent = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.accessibilityEnabled) {
          Spacer(modifier = Modifier.height(8.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  Icons.Rounded.Lock,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                  tint = AmberWarning,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Android 13+ Sideloaded APK Tip",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text =
                  "If Android shows 'Restricted setting' when enabling Accessibility, open App Info → tap the top-right ⋮ menu → 'Allow restricted settings', then return to Accessibility.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(6.dp))
              OutlinedButton(onClick = onOpenAppInfo) {
                Text("Open FloatType App Info")
              }
            }
          }
        }
      },
    )

    // 3. Notifications (Android 13+)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      PermissionGuideCard(
        icon = Icons.Rounded.NotificationsActive,
        title = "3. Foreground Service Notifications",
        granted = permissions.notificationGranted,
        whyNeeded =
          "Android requires a persistent notification while the floating overlay is active so the system does not kill the service in the background.",
        howToToggle = "Grant or revoke anytime under Android Settings → Apps → FloatType → Notifications.",
        actionLabel =
          if (permissions.notificationGranted) "Notifications Granted"
          else "Allow Notifications",
        onAction = onRequestNotificationPermission,
      )
    }

    // YouTube Workflow Quick Guide
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "How to Auto-Type in YouTube or Any App",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Text("1. Paste your keyword list (e.g. আমি,আমরা,আমাদের,তোমাদের) in Editor.", style = MaterialTheme.typography.bodySmall)
        Text("2. Turn ON the Floating switch in the top header.", style = MaterialTheme.typography.bodySmall)
        Text("3. Open YouTube and tap the search bar or tag input box.", style = MaterialTheme.typography.bodySmall)
        Text("4. Tap the floating FT bubble and press RUN.", style = MaterialTheme.typography.bodySmall)
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(
        onClick = onRefreshStatus,
        modifier = Modifier.weight(1f),
      ) {
        Text("Refresh Status")
      }
      if (showContinueButton) {
        Button(
          onClick = onContinueToApp,
          modifier = Modifier.weight(1.4f),
        ) {
          Text("Continue to FloatType", fontWeight = FontWeight.Bold)
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))
  }
}

@Composable
private fun PermissionGuideCard(
  icon: ImageVector,
  title: String,
  granted: Boolean,
  whyNeeded: String,
  howToToggle: String,
  actionLabel: String,
  onAction: () -> Unit,
  extraContent: (@Composable () -> Unit)? = null,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = (if (granted) EmeraldSuccess else AmberWarning).copy(alpha = 0.14f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
              contentDescription = null,
              tint = if (granted) EmeraldSuccess else AmberWarning,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (granted) "Enabled" else "Required",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (granted) EmeraldSuccess else AmberWarning,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "Why needed: $whyNeeded",
        style = MaterialTheme.typography.bodySmall,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = howToToggle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      extraContent?.invoke()

      Spacer(modifier = Modifier.height(10.dp))
      FilledTonalButton(onClick = onAction, modifier = Modifier.fillMaxWidth()) {
        Text(actionLabel)
        Spacer(modifier = Modifier.width(6.dp))
        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
      }
    }
  }
}
