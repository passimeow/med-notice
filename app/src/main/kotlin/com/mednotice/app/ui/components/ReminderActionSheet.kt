package com.mednotice.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.mednotice.app.domain.InjectionRotationInfo
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.ui.theme.MedNoticeTheme

data class PendingReminderPrompt(
  val medicationId: Long,
  val scheduleId: Long,
  val medicationName: String,
  val dosage: String,
  val scheduledTimeText: String,
  val injectionGuidance: String? = null,
  val suggestedInjectionSite: String? = null,
  val triggerToken: Long = System.currentTimeMillis(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderActionSheet(
  prompt: PendingReminderPrompt,
  rotationInfo: InjectionRotationInfo?,
  onDismiss: () -> Unit,
  onTake: (selectedSite: String?) -> Unit,
  onRemindIn5Min: () -> Unit,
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
      onTake = onTake,
      onRemindIn5Min = onRemindIn5Min,
      onSnooze1Hour = onSnooze1Hour,
      onSkip = onSkip,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReminderActionSheetContent(
  prompt: PendingReminderPrompt,
  rotationInfo: InjectionRotationInfo?,
  onTake: (selectedSite: String?) -> Unit,
  onRemindIn5Min: () -> Unit,
  onSnooze1Hour: () -> Unit,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isInjectable = rotationInfo != null ||
    !prompt.injectionGuidance.isNullOrBlank() ||
    !prompt.suggestedInjectionSite.isNullOrBlank()

  val initialSite = rotationInfo?.nextRecommendedSite
    ?: prompt.suggestedInjectionSite.orEmpty()
  var selectedSite by remember(prompt.triggerToken, initialSite) { mutableStateOf(initialSite) }

  val siteChips = remember(rotationInfo, prompt.suggestedInjectionSite) {
    val combined = linkedSetOf<String>()
    rotationInfo?.configuredSites?.forEach { combined += it }
    prompt.suggestedInjectionSite?.takeIf { it.isNotBlank() }?.let { combined += it }
    if (combined.isEmpty() && isInjectable) {
      InjectionSiteTracker.commonSites.take(4).forEach { combined += it }
    }
    combined.toList()
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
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
            if (prompt.scheduledTimeText.isNotBlank()) {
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
      val guidance = rotationInfo?.reminderSummaryText() ?: prompt.injectionGuidance
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!guidance.isNullOrBlank()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Vaccines,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = guidance,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
          if (siteChips.isNotEmpty()) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              siteChips.forEach { site ->
                val isSelected = selectedSite.equals(site, ignoreCase = true)
                FilterChip(
                  selected = isSelected,
                  onClick = { selectedSite = site },
                  leadingIcon = if (isSelected) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                  } else null,
                  label = { Text(site) },
                )
              }
            }
          }
        }
      }
    }

    // Exact 4 ordered options: 1. Take, 2. Remind in 5 min, 3. Snooze 1 hour, 4. Skip
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Button(
        onClick = {
          val resolvedSite = if (isInjectable) selectedSite.trim().takeIf { it.isNotEmpty() } else null
          onTake(resolvedSite)
        },
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (isInjectable && selectedSite.isNotBlank()) "Take · $selectedSite" else "Take",
          style = MaterialTheme.typography.labelLarge,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = onRemindIn5Min,
          modifier = Modifier
            .weight(1f)
            .height(50.dp),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Remind in 5", style = MaterialTheme.typography.labelLarge)
        }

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
      }

      OutlinedButton(
        onClick = onSkip,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Skip", style = MaterialTheme.typography.labelLarge)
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
          injectionGuidance = "Last: Left Arm · Next: Right Arm",
          suggestedInjectionSite = "Right Arm",
        ),
        rotationInfo = InjectionRotationInfo(
          configuredSites = listOf("Left Arm", "Right Arm"),
          rotateSites = true,
          lastSite = "Left Arm",
          lastInjectedAtMillis = 1764032400000L,
          lastInjectedElapsedLabel = "7d ago",
          nextRecommendedSite = "Right Arm",
        ),
        onTake = {},
        onRemindIn5Min = {},
        onSnooze1Hour = {},
        onSkip = {},
        modifier = Modifier.padding(top = 20.dp),
      )
    }
  }
}
