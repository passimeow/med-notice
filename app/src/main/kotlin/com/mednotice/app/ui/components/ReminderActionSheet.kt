package com.mednotice.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.domain.DoseIntervalCalculator
import com.mednotice.app.domain.InjectionArea
import com.mednotice.app.domain.InjectionRotationInfo
import com.mednotice.app.domain.InjectionSide
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.ParsedInjectionSite
import com.mednotice.app.ui.theme.MedNoticeTheme

data class PendingReminderPrompt(
  val medicationId: Long,
  val scheduleId: Long,
  val medicationName: String,
  val dosage: String,
  val scheduledTimeText: String,
  val injectionGuidance: String? = null,
  val suggestedInjectionSite: String? = null,
  val isPrnReminder: Boolean = false,
  val triggerToken: Long = System.currentTimeMillis(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderActionSheet(
  prompt: PendingReminderPrompt,
  rotationInfo: InjectionRotationInfo?,
  prnDefaultIntervalHours: Int? = null,
  onDismiss: () -> Unit,
  onTake: (selectedSite: String?, nextPrnReminderAtMillis: Long?) -> Unit,
  onSnooze1Hour: () -> Unit,
  onSkip: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    ReminderActionSheetContent(
      prompt = prompt,
      rotationInfo = rotationInfo,
      prnDefaultIntervalHours = prnDefaultIntervalHours,
      onTake = onTake,
      onSnooze1Hour = onSnooze1Hour,
      onSkip = onSkip,
    )
  }
}

@Composable
internal fun ReminderActionSheetContent(
  prompt: PendingReminderPrompt,
  rotationInfo: InjectionRotationInfo?,
  prnDefaultIntervalHours: Int? = null,
  onTake: (selectedSite: String?, nextPrnReminderAtMillis: Long?) -> Unit,
  onSnooze1Hour: () -> Unit,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isInjectable = rotationInfo != null ||
    !prompt.injectionGuidance.isNullOrBlank() ||
    !prompt.suggestedInjectionSite.isNullOrBlank()

  val fallbackParsed = remember(prompt.suggestedInjectionSite) {
    prompt.suggestedInjectionSite?.takeIf { it.isNotBlank() }?.let { InjectionSiteTracker.parseSite(it) }
  }
  val initialArea = rotationInfo?.selectedArea ?: fallbackParsed?.area ?: InjectionArea.ARM
  val initialCustom = rotationInfo?.customAreaName ?: fallbackParsed?.customAreaName.orEmpty()
  val initialSide = rotationInfo?.nextRecommendedSide
    ?: fallbackParsed?.side?.takeUnless { it == InjectionSide.NONE && initialArea != InjectionArea.OTHER }
    ?: InjectionSide.LEFT

  var selectedArea by remember(prompt.triggerToken, initialArea) { mutableStateOf(initialArea) }
  var customAreaName by remember(prompt.triggerToken, initialCustom) { mutableStateOf(initialCustom) }
  var selectedSide by remember(prompt.triggerToken, initialSide) { mutableStateOf(initialSide) }
  var isAreaExpanded by remember(prompt.triggerToken, rotationInfo?.hasExplicitArea) {
    mutableStateOf(rotationInfo?.hasExplicitArea == false && fallbackParsed == null)
  }
  val repeatIntervalHours = prnDefaultIntervalHours?.takeIf { it > 0 } ?: 6
  var remindAgainAfterTake by remember(prompt.triggerToken) { mutableStateOf(false) }

  val resolvedSite = if (isInjectable) {
    InjectionSiteTracker.formatSite(selectedArea, customAreaName, selectedSide).takeIf { it.isNotBlank() }
  } else {
    null
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp)
      .navigationBarsPadding()
      .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier
          .size(50.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (isInjectable) Icons.Rounded.Vaccines else Icons.Rounded.Medication,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(26.dp),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = prompt.medicationName.ifBlank { "Medication Reminder" },
          style = MaterialTheme.typography.headlineSmall,
        )
        Text(
          text = buildString {
            if (prompt.dosage.isNotBlank()) append(prompt.dosage)
            if (prompt.isPrnReminder) {
              if (isNotEmpty()) append(" · ")
              append(
                if (prompt.scheduledTimeText.isNotBlank()) "As-needed reminder (${prompt.scheduledTimeText})"
                else "As-needed reminder"
              )
            } else if (prompt.scheduledTimeText.isNotBlank()) {
              if (isNotEmpty()) append(" · ")
              append("Scheduled for ${prompt.scheduledTimeText}")
            }
          }.ifBlank { "Reminder due now" },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (isInjectable) {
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
        onToggleAreaPickerExpanded = { isAreaExpanded = !isAreaExpanded },
        onSelectArea = { newArea ->
          selectedArea = newArea
          if (newArea != InjectionArea.OTHER && selectedSide == InjectionSide.NONE) {
            selectedSide = InjectionSide.LEFT
          }
        },
        onCustomAreaNameChange = { customAreaName = it },
        onSelectSide = { selectedSide = it },
      )
    }

    if (prompt.isPrnReminder) {
      val nextTriggerPreview = remember(remindAgainAfterTake, repeatIntervalHours) {
        val now = System.currentTimeMillis()
        DoseIntervalCalculator.formatClockOrDateTime(now + repeatIntervalHours * 3_600_000L, now)
      }
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (remindAgainAfterTake) {
          MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
          MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = if (remindAgainAfterTake) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(20.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Remind me again in ${repeatIntervalHours}h",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = if (remindAgainAfterTake) {
                "Next reminder will fire at $nextTriggerPreview"
              } else {
                "Optional follow-up reminder after taking this dose"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = remindAgainAfterTake,
            onCheckedChange = { remindAgainAfterTake = it },
          )
        }
      }
    }

    // Exact 3 ordered options: 1. Take, 2. Snooze 1 hr, 3. Skip
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Button(
        onClick = {
          val nextReminder = if (prompt.isPrnReminder && remindAgainAfterTake) {
            System.currentTimeMillis() + repeatIntervalHours * 3_600_000L
          } else {
            null
          }
          onTake(resolvedSite, nextReminder)
        },
        enabled = !isInjectable || selectedArea != InjectionArea.OTHER || customAreaName.trim().isNotEmpty(),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (resolvedSite != null) "Take · $resolvedSite" else "Take",
          style = MaterialTheme.typography.labelLarge,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = onSnooze1Hour,
          modifier = Modifier
            .weight(1f)
            .height(50.dp),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Snooze 1 hr", style = MaterialTheme.typography.labelLarge)
        }

        OutlinedButton(
          onClick = onSkip,
          modifier = Modifier
            .weight(1f)
            .height(50.dp),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Skip", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

@Preview(showBackground = true, name = "Reminder Action Sheet (Injectable)")
@Composable
fun ReminderActionSheetPreview() {
  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
      ReminderActionSheetContent(
        prompt = PendingReminderPrompt(
          medicationId = 3L,
          scheduleId = 3L,
          medicationName = "Weekly B12",
          dosage = "1 mL",
          scheduledTimeText = "7:00 PM",
          injectionGuidance = "Last: Left Stomach · Next: Right Stomach",
          suggestedInjectionSite = "Right Stomach",
        ),
        rotationInfo = InjectionRotationInfo(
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
        ),
        onTake = { _, _ -> },
        onSnooze1Hour = {},
        onSkip = {},
        modifier = Modifier.padding(top = 20.dp),
      )
    }
  }
}
