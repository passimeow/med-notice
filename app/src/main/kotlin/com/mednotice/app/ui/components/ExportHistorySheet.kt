package com.mednotice.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.TableChart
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.domain.ExportRange
import com.mednotice.app.domain.HistoryExporter
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportHistorySheet(
  medications: List<MedicationWithSchedules>,
  allLogs: List<DoseLogEntity>,
  onDismiss: () -> Unit,
  onShareDoctorSummary: (summaryText: String) -> Unit,
  onCopyDoctorSummary: (summaryText: String) -> Unit,
  onShareCsv: (csvText: String, fileName: String) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedRange by remember { mutableStateOf(ExportRange.LAST_30_DAYS) }

  val now = remember { ZonedDateTime.now() }
  val filteredLogs = remember(allLogs, selectedRange) {
    HistoryExporter.filterLogsByRange(allLogs, selectedRange, now)
  }
  val summaryText = remember(medications, allLogs, selectedRange) {
    HistoryExporter.buildDoctorSummaryText(medications, allLogs, selectedRange, now)
  }
  val csvText = remember(filteredLogs) {
    HistoryExporter.buildCsv(filteredLogs)
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Export History",
          style = MaterialTheme.typography.headlineSmall,
        )
        Text(
          text = "Share a clean medication summary or CSV spreadsheet for doctor visits or personal records.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ExportRange.entries.forEach { range ->
          FilterChip(
            selected = selectedRange == range,
            onClick = { selectedRange = range },
            label = { Text(range.label) },
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Preview (${filteredLogs.size} dose entries)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = summaryText,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 8,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = { onShareDoctorSummary(summaryText) },
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            Icons.Rounded.Description,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "  Share Doctor Summary",
            style = MaterialTheme.typography.labelLarge,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = {
              val suffix = when (selectedRange) {
                ExportRange.LAST_7_DAYS -> "7d"
                ExportRange.LAST_30_DAYS -> "30d"
                ExportRange.ALL_TIME -> "all"
              }
              onShareCsv(csvText, "med_notice_history_$suffix.csv")
            },
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(
              Icons.Rounded.TableChart,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Text("  Export CSV")
          }

          OutlinedButton(
            onClick = { onCopyDoctorSummary(summaryText) },
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(
              Icons.Rounded.ContentCopy,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Text("  Copy Text")
          }
        }
      }
    }
  }
}
