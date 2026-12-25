package com.mednotice.app.widget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.ui.theme.MedNoticeTheme

@Composable
private fun UpcomingWidgetVisualPreview(
  state: UpcomingWidgetState,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.background,
    tonalElevation = 2.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Med Notice",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = state.dateSubtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text = state.progressPillText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.tertiaryContainer,
        ) {
          Text(
            text = "+ Log",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
          )
        }
      }

      state.visibleItems.forEach { item ->
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = if (item.isDue) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
          } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
          },
          border = if (item.isDue) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
          } else {
            null
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(start = 12.dp, top = 9.dp, end = 8.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.medicationName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = item.metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Surface(
              shape = CircleShape,
              color = if (item.isDue || !item.isInjectable) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.primaryContainer
              },
            ) {
              Text(
                text = if (item.isInjectable) "Site →" else "✓ Take",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (item.isDue || !item.isInjectable) {
                  MaterialTheme.colorScheme.onPrimary
                } else {
                  MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
          }
        }
      }

      if (state.overflowCount > 0) {
        Text(
          text = "+ ${state.overflowCount} more upcoming today · tap to view",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.align(Alignment.CenterHorizontally),
        )
      }
    }
  }
}

private fun sampleWidgetState() = UpcomingWidgetState(
  dateSubtitle = "Fri, Dec 25",
  progressPillText = "1/4 taken",
  visibleItems = listOf(
    UpcomingWidgetDoseItem(
      medicationId = 1L,
      scheduleId = 1L,
      dateKey = "2026-12-25",
      medicationName = "Lisinopril",
      dosage = "10 mg",
      metaLine = "Due now · 12:00 PM · 10 mg",
      isDue = true,
      isPrnReminder = false,
      isInjectable = false,
      triggerAtMillis = 0L,
      scheduledTimeText = "12:00 PM",
    ),
    UpcomingWidgetDoseItem(
      medicationId = 3L,
      scheduleId = 3L,
      dateKey = "2026-12-25",
      medicationName = "Weekly B12",
      dosage = "1 mL",
      metaLine = "7:00 PM · 1 mL · Right Stomach",
      isDue = false,
      isPrnReminder = false,
      isInjectable = true,
      triggerAtMillis = 1L,
      scheduledTimeText = "7:00 PM",
      suggestedInjectionSite = "Right Stomach",
    ),
    UpcomingWidgetDoseItem(
      medicationId = 4L,
      scheduleId = 0L,
      dateKey = "2026-12-25",
      medicationName = "Advil (Ibuprofen)",
      dosage = "200 mg",
      metaLine = "PRN · 9:15 PM · 200 mg",
      isDue = false,
      isPrnReminder = true,
      isInjectable = false,
      triggerAtMillis = 2L,
      scheduledTimeText = "9:15 PM",
    ),
  ),
  overflowCount = 1,
  emptyTitle = "",
  emptySubtitle = "",
)

@Preview(showBackground = true, widthDp = 360, name = "Widget — Upcoming Meds (Light)")
@Composable
fun UpcomingWidgetLightPreview() {
  MedNoticeTheme(darkTheme = false) {
    Box(
      modifier = Modifier
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .padding(16.dp),
    ) {
      UpcomingWidgetVisualPreview(state = sampleWidgetState())
    }
  }
}

@Preview(showBackground = true, widthDp = 360, name = "Widget — Upcoming Meds (Dark)")
@Composable
fun UpcomingWidgetDarkPreview() {
  MedNoticeTheme(darkTheme = true) {
    Box(
      modifier = Modifier
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .padding(16.dp),
    ) {
      UpcomingWidgetVisualPreview(state = sampleWidgetState())
    }
  }
}
