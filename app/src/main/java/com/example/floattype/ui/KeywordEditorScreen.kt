package com.example.floattype.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun KeywordEditorScreen(
  strings: UiStrings,
  editorText: String,
  onEditorTextChange: (String) -> Unit,
  onPasteClick: () -> Unit,
  onClearClick: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.Top,
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Text(
          text = strings.editorTitle,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = editorText,
          onValueChange = onEditorTextChange,
          modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 420.dp),
          placeholder = { Text(strings.editorHint) },
          shape = RoundedCornerShape(14.dp),
          singleLine = false,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = onPasteClick,
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.paste)
          }
          OutlinedButton(
            onClick = onClearClick,
            enabled = editorText.isNotEmpty(),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.Clear, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.clear)
          }
        }
      }
    }
  }
}
