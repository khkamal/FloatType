package com.example.floattype.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Brightness7
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.floattype.model.AppLanguage
import com.example.floattype.model.PermissionSnapshot
import com.example.floattype.model.ThemeMode
import com.example.floattype.ui.UiStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.TealSecondary

@Composable
fun TopAppHeader(
  strings: UiStrings,
  permissions: PermissionSnapshot,
  floatingModeEnabled: Boolean,
  themeMode: ThemeMode,
  language: AppLanguage,
  onToggleFloatingMode: (Boolean) -> Unit,
  onAccessibilityStatusClick: () -> Unit,
  onCycleTheme: () -> Unit,
  onToggleLanguage: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    shadowElevation = 2.dp,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        // App Logo + Name + Accessibility status
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                  Brush.linearGradient(
                    colors = listOf(IndigoPrimary, TealSecondary)
                  )
                ),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "FT",
              color = Color.White,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 16.sp,
            )
          }

          Spacer(modifier = Modifier.width(10.dp))

          Column {
            Text(
              text = strings.appTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val statusColor =
              if (permissions.accessibilityEnabled) EmeraldSuccess else AmberWarning
            val statusText =
              if (permissions.accessibilityEnabled) strings.a11yConnected
              else strings.a11yDisconnected
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable(onClick = onAccessibilityStatusClick)
                  .padding(vertical = 2.dp, horizontal = 2.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        // Theme & Language quick buttons + Floating Mode switch
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onToggleLanguage, modifier = Modifier.size(36.dp)) {
            Icon(
              imageVector = Icons.Rounded.Translate,
              contentDescription = "Switch Language (${language.displayName})",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(onClick = onCycleTheme, modifier = Modifier.size(36.dp)) {
            Icon(
              imageVector =
                when (themeMode) {
                  ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                  ThemeMode.LIGHT -> Icons.Rounded.Brightness7
                  ThemeMode.DARK -> Icons.Rounded.Brightness4
                },
              contentDescription = "Theme Mode",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier
                .clip(RoundedCornerShape(14.dp))
                .border(
                  width = 1.dp,
                  color =
                    if (floatingModeEnabled) EmeraldSuccess.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                  shape = RoundedCornerShape(14.dp),
                )
                .background(
                  if (floatingModeEnabled) EmeraldSuccess.copy(alpha = 0.1f)
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                )
                .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
          ) {
            Text(
              text = strings.floatingMode,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color =
                if (floatingModeEnabled) EmeraldSuccess
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Switch(
              checked = floatingModeEnabled,
              onCheckedChange = onToggleFloatingMode,
              colors =
                SwitchDefaults.colors(
                  checkedThumbColor = Color.White,
                  checkedTrackColor = EmeraldSuccess,
                ),
            )
          }
        }
      }
    }
  }
}
