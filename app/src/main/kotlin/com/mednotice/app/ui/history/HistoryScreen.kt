package com.mednotice.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.ui.theme.MedNoticeColors
import com.mednotice.app.ui.theme.MedNoticeTheme
import com.mednotice.app.ui.today.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
  uiState: HistoryUiState,
  onSearchQueryChange: (String) -> Unit,
  onSelectMedicationFilter: (String?) -> Unit,
  onDeleteLog: (DoseLogEntity) -> Unit,
  onOpenExport: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    TopAppBar(
      title = {
        Column {
          Text("History", style = MaterialTheme.typography.headlineMedium)
          Text(
            text = "${uiState.allLogs.size} logged doses",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      actions = {
        FilledTonalButton(
          onClick = onOpenExport,
          modifier = Modifier.padding(end = 12.dp),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Export")
        }
      },
      colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
      ),
    )

    if (uiState.isLoading) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      return
    }

    if (uiState.allLogs.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
          )
          Text("No dose history yet", style = MaterialTheme.typography.titleLarge)
          Text(
            text = "Scheduled doses you check off and manual logs like Advil will appear here with exact timestamps.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      return
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Last Taken Quick Reference
      if (uiState.lastTakenSummaries.isNotEmpty()) {
        item(key = "last_taken_title") {
          Text(
            text = "Last Taken Overview",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
          )
        }
        item(key = "last_taken_row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(
              items = uiState.lastTakenSummaries,
              key = { it.medicationName },
            ) { summary ->
              val isSelected = uiState.selectedMedicationFilter.equals(summary.medicationName, ignoreCase = true)
              LastTakenCard(
                summary = summary,
                isSelected = isSelected,
                onClick = { onSelectMedicationFilter(summary.medicationName) },
              )
            }
          }
        }
      }

      // Search & Filter
      item(key = "search_bar") {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search medication, site, or notes...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
              {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
              }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )

          if (uiState.medicationFilterOptions.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              item {
                FilterChip(
                  selected = uiState.selectedMedicationFilter == null,
                  onClick = { onSelectMedicationFilter(null) },
                  label = { Text("All") },
                )
              }
              items(uiState.medicationFilterOptions) { medName ->
                FilterChip(
                  selected = uiState.selectedMedicationFilter.equals(medName, ignoreCase = true),
                  onClick = { onSelectMedicationFilter(medName) },
                  label = { Text(medName) },
                )
              }
            }
          }
        }
      }

      if (uiState.dayGroups.isEmpty()) {
        item(key = "no_matches") {
          Text(
            text = "No entries match your filter.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
          )
        }
      } else {
        uiState.dayGroups.forEach { group ->
          item(key = "header_${group.dateKey}") {
            Text(
              text = group.dayHeader,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
            )
          }
          items(
            items = group.logs,
            key = { "log_${it.id}" },
          ) { log ->
            HistoryLogCard(
              log = log,
              onDelete = { onDeleteLog(log) },
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LastTakenCard(
  summary: LastTakenSummary,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(
      width = if (isSelected) 1.5.dp else 1.dp,
      color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
    ),
    modifier = Modifier
      .width(172.dp)
      .clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = summary.medicationName,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (summary.dosage.isNotBlank()) {
        Text(
          text = summary.dosage,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = summary.elapsedLabel,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = summary.clockLabel,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!summary.lastInjectionSite.isNullOrBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Vaccines,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(13.dp),
          )
          Text(
            text = summary.lastInjectionSite,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun HistoryLogCard(
  log: DoseLogEntity,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = if (log.status == DoseStatus.TAKEN) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
        contentDescription = log.status.label,
        tint = if (log.status == DoseStatus.TAKEN) {
          MedNoticeColors.extended.success
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(22.dp),
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = log.medicationName,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          StatusPill(
            text = log.logSource.label,
            containerColor = when (log.logSource) {
              DoseSource.SCHEDULED -> MaterialTheme.colorScheme.primaryContainer
              DoseSource.AS_NEEDED -> MaterialTheme.colorScheme.tertiaryContainer
              DoseSource.MANUAL_ADHOC -> MaterialTheme.colorScheme.secondaryContainer
            },
            contentColor = when (log.logSource) {
              DoseSource.SCHEDULED -> MaterialTheme.colorScheme.onPrimaryContainer
              DoseSource.AS_NEEDED -> MaterialTheme.colorScheme.onTertiaryContainer
              DoseSource.MANUAL_ADHOC -> MaterialTheme.colorScheme.onSecondaryContainer
            },
          )
        }

        Text(
          text = buildString {
            append(ScheduleCalculator.formatTimeMillis(log.takenAtMillis))
            if (log.dosage.isNotBlank()) append(" · ${log.dosage}")
            if (log.status == DoseStatus.SKIPPED) append(" · Skipped")
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!log.injectionSite.isNullOrBlank()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Vaccines,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Injection site: ${log.injectionSite}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        if (log.notes.isNotBlank()) {
          Text(
            text = log.notes,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      IconButton(onClick = onDelete) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = "Delete entry",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "History Timeline")
@Composable
fun HistoryScreenPreview() {
  val sampleLogs = listOf(
    DoseLogEntity(
      id = 1L,
      medicationName = "Advil (Ibuprofen)",
      dosage = "200 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.AS_NEEDED,
      takenAtMillis = 1764623700000L,
      notes = "Afternoon headache",
    ),
    DoseLogEntity(
      id = 2L,
      medicationName = "Lisinopril",
      dosage = "10 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = 1764597900000L,
    ),
    DoseLogEntity(
      id = 3L,
      medicationName = "Weekly B12",
      dosage = "1 mL",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = 1764550000000L,
      injectionSite = "Left Arm",
      notes = "No soreness",
    ),
  )

  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      HistoryScreen(
        uiState = HistoryUiState(
          isLoading = false,
          medicationFilterOptions = listOf("Advil (Ibuprofen)", "Lisinopril", "Weekly B12"),
          lastTakenSummaries = listOf(
            LastTakenSummary("Advil (Ibuprofen)", "200 mg", 1764623700000L, "2h 15m ago", "3:15 PM"),
            LastTakenSummary("Weekly B12", "1 mL", 1764550000000L, "Yesterday", "Yesterday 6:45 PM", "Left Arm"),
            LastTakenSummary("Lisinopril", "10 mg", 1764597900000L, "9h 25m ago", "8:05 AM"),
          ),
          dayGroups = listOf(
            DayLogGroup("2026-12-01", "Today", sampleLogs.take(2)),
            DayLogGroup("2026-11-30", "Yesterday", sampleLogs.drop(2)),
          ),
          allLogs = sampleLogs,
        ),
        onSearchQueryChange = {},
        onSelectMedicationFilter = {},
        onDeleteLog = {},
        onOpenExport = {},
      )
    }
  }
}
