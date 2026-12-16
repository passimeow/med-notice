package com.mednotice.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.domain.InjectionArea
import com.mednotice.app.domain.InjectionRotationInfo
import com.mednotice.app.domain.InjectionSide
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.ParsedInjectionSite
import com.mednotice.app.ui.theme.MedNoticeTheme

@Composable
fun InjectionSitePickerDialog(
  medicationName: String,
  dosage: String,
  rotationInfo: InjectionRotationInfo?,
  onDismiss: () -> Unit,
  onConfirm: (selectedSite: String?) -> Unit,
) {
  val initialArea = rotationInfo?.selectedArea ?: InjectionArea.ARM
  val initialCustomArea = rotationInfo?.customAreaName.orEmpty()
  val initialSide = rotationInfo?.nextRecommendedSide ?: InjectionSide.LEFT

  var selectedArea by remember(medicationName, initialArea) { mutableStateOf(initialArea) }
  var customAreaName by remember(medicationName, initialCustomArea) { mutableStateOf(initialCustomArea) }
  var selectedSide by remember(medicationName, initialSide) { mutableStateOf(initialSide) }
  var isAreaExpanded by remember(medicationName, rotationInfo?.hasExplicitArea) {
    mutableStateOf(rotationInfo?.hasExplicitArea != true)
  }

  val resolvedSite = InjectionSiteTracker.formatSite(
    area = selectedArea,
    customAreaName = customAreaName,
    side = selectedSide,
  ).takeIf { it.isNotBlank() }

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
      InjectionSitePickerBody(
        rotationInfo = rotationInfo,
        selectedArea = selectedArea,
        customAreaName = customAreaName,
        selectedSide = selectedSide,
        isAreaExpanded = isAreaExpanded,
        onToggleAreaExpanded = { isAreaExpanded = !isAreaExpanded },
        onSelectArea = { newArea ->
          selectedArea = newArea
          if (newArea != InjectionArea.OTHER && selectedSide == InjectionSide.NONE) {
            selectedSide = InjectionSide.LEFT
          }
        },
        onCustomAreaNameChange = { customAreaName = it },
        onSelectSide = { selectedSide = it },
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(resolvedSite) },
        enabled = selectedArea != InjectionArea.OTHER || customAreaName.trim().isNotEmpty(),
      ) {
        Text(if (resolvedSite != null) "Take · $resolvedSite" else "Take Dose")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
internal fun InjectionSitePickerBody(
  rotationInfo: InjectionRotationInfo?,
  selectedArea: InjectionArea,
  customAreaName: String,
  selectedSide: InjectionSide,
  isAreaExpanded: Boolean,
  onToggleAreaExpanded: () -> Unit,
  onSelectArea: (InjectionArea) -> Unit,
  onCustomAreaNameChange: (String) -> Unit,
  onSelectSide: (InjectionSide) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    LastAppliedSiteCallout(
      lastSite = rotationInfo?.lastSite,
      elapsedLabel = rotationInfo?.lastInjectedElapsedLabel,
      clockLabel = rotationInfo?.lastInjectedClockLabel,
    )

    AreaAndSidePicker(
      selectedArea = selectedArea,
      customAreaName = customAreaName,
      selectedSide = selectedSide,
      isAreaPickerExpanded = isAreaExpanded,
      rotationInfo = rotationInfo,
      onToggleAreaPickerExpanded = onToggleAreaExpanded,
      onSelectArea = onSelectArea,
      onCustomAreaNameChange = onCustomAreaNameChange,
      onSelectSide = onSelectSide,
    )
  }
}

@Preview(showBackground = true, name = "Confirm Injection Site Dialog")
@Composable
fun InjectionSitePickerDialogPreview() {
  val sampleRotation = InjectionRotationInfo(
    configuredSites = listOf("Left Stomach", "Right Stomach"),
    rotateSites = true,
    selectedArea = InjectionArea.STOMACH,
    hasExplicitArea = true,
    lastSite = "Left Stomach",
    lastParsedSite = ParsedInjectionSite(InjectionArea.STOMACH, side = InjectionSide.LEFT),
    lastInjectedAtMillis = 1764032400000L,
    lastInjectedElapsedLabel = "7d ago",
    lastInjectedClockLabel = "Dec 9, 7:00 PM",
    nextRecommendedSite = "Right Stomach",
  )

  MedNoticeTheme {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.padding(16.dp),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Vaccines,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text("Confirm Injection Site", style = MaterialTheme.typography.headlineSmall)
          Text(
            text = "Weekly B12 · 1 mL",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        InjectionSitePickerBody(
          rotationInfo = sampleRotation,
          selectedArea = InjectionArea.STOMACH,
          customAreaName = "",
          selectedSide = InjectionSide.RIGHT,
          isAreaExpanded = false,
          onToggleAreaExpanded = {},
          onSelectArea = {},
          onCustomAreaNameChange = {},
          onSelectSide = {},
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = {}) { Text("Cancel") }
          Button(onClick = {}) { Text("Take · Right Stomach") }
        }
      }
    }
  }
}
