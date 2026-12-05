package com.mednotice.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mednotice.app.domain.InjectionRotationInfo
import com.mednotice.app.domain.InjectionSiteTracker

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InjectionSitePickerDialog(
  medicationName: String,
  dosage: String,
  rotationInfo: InjectionRotationInfo?,
  onDismiss: () -> Unit,
  onConfirm: (selectedSite: String?) -> Unit,
) {
  val suggestedSite = rotationInfo?.nextRecommendedSite.orEmpty()
  var selectedSite by remember(medicationName, suggestedSite) { mutableStateOf(suggestedSite) }
  var customInput by remember { mutableStateOf("") }

  val chipOptions = remember(rotationInfo) {
    val combined = linkedSetOf<String>()
    rotationInfo?.configuredSites?.forEach { combined += it }
    if (combined.isEmpty()) {
      InjectionSiteTracker.commonSites.forEach { combined += it }
    } else {
      InjectionSiteTracker.commonSites.forEach { site ->
        if (combined.none { it.equals(site, ignoreCase = true) }) {
          combined += site
        }
      }
    }
    combined.toList()
  }

  val resolvedSite = customInput.trim().ifEmpty { selectedSite.trim() }.takeIf { it.isNotEmpty() }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Rounded.Vaccines,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Confirm Injection Site")
        Text(
          text = if (dosage.isNotBlank()) "$medicationName · $dosage" else medicationName,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (rotationInfo != null && (!rotationInfo.lastSite.isNullOrBlank() || !rotationInfo.nextRecommendedSite.isNullOrBlank())) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              if (!rotationInfo.lastSite.isNullOrBlank()) {
                val whenPart = rotationInfo.lastInjectedElapsedLabel?.let { " ($it)" } ?: ""
                Text(
                  text = "Last injected: ${rotationInfo.lastSite}$whenPart",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              if (!rotationInfo.nextRecommendedSite.isNullOrBlank()) {
                Text(
                  text = if (rotationInfo.rotateSites) {
                    "Suggested next: ${rotationInfo.nextRecommendedSite}"
                  } else {
                    "Saved site: ${rotationInfo.nextRecommendedSite}"
                  },
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        Text(
          text = "Where did you inject this dose?",
          style = MaterialTheme.typography.labelLarge,
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          chipOptions.forEach { site ->
            val isSelected = customInput.isBlank() && selectedSite.equals(site, ignoreCase = true)
            FilterChip(
              selected = isSelected,
              onClick = {
                selectedSite = site
                customInput = ""
              },
              leadingIcon = if (isSelected) {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
              } else null,
              label = { Text(site) },
            )
          }
        }

        OutlinedTextField(
          value = customInput,
          onValueChange = { customInput = it },
          label = { Text("Or enter another area") },
          placeholder = { Text("e.g., Upper left abdomen") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(resolvedSite) },
      ) {
        Text(
          if (resolvedSite != null) "Log · $resolvedSite" else "Log Dose"
        )
      }
    },
    dismissButton = {
      Row {
        TextButton(onClick = onDismiss) {
          Text("Cancel")
        }
      }
    },
  )
}
