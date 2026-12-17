package com.mednotice.app.ui.history

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.domain.CalendarMonthCell
import com.mednotice.app.domain.CalendarMonthStats
import com.mednotice.app.domain.HistoryCalendarCalculator
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.ui.theme.MedNoticeColors
import com.mednotice.app.ui.theme.MedNoticeTheme
import com.mednotice.app.ui.today.StatusPill
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
  uiState: HistoryUiState,
  onViewModeChange: (HistoryViewMode) -> Unit = {},
  onToggleFilterExpanded: () -> Unit = {},
  onSelectDate: (LocalDate) -> Unit = {},
  onStepMonth: (Long) -> Unit = {},
  onJumpToToday: () -> Unit = {},
  onSearchQueryChange: (String) -> Unit,
  onSelectMedicationFilter: (String?) -> Unit,
  onDeleteLog: (DoseLogEntity) -> Unit,
  onOpenExport: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isSearchExpanded by remember { mutableStateOf(false) }
  val showSearchField = isSearchExpanded || uiState.searchQuery.isNotEmpty()

  Column(modifier = modifier.fillMaxSize()) {
    TopAppBar(
      title = {
        Column {
          Text("History", style = MaterialTheme.typography.headlineMedium)
          val dosesLabel = if (uiState.allLogs.size == 1) "1 dose" else "${uiState.allLogs.size} doses"
          val daysLabel = if (uiState.totalLoggedDays == 1) "1 day" else "${uiState.totalLoggedDays} days"
          Text(
            text = if (uiState.allLogs.isEmpty()) "0 logged doses" else "$dosesLabel · $daysLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      actions = {
        if (uiState.allLogs.isNotEmpty()) {
          IconButton(
            onClick = {
              if (showSearchField && uiState.searchQuery.isNotEmpty()) {
                onSearchQueryChange("")
                isSearchExpanded = false
              } else {
                isSearchExpanded = !isSearchExpanded
              }
            },
          ) {
            Icon(
              imageVector = if (showSearchField) Icons.Rounded.Close else Icons.Rounded.Search,
              contentDescription = if (showSearchField) "Close search" else "Search history",
              tint = if (showSearchField) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            )
          }
        }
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
            text = "Scheduled doses you check off and manual logs like Advil will appear here on the calendar with exact timestamps.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      return
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Compact view mode toggle + collapsible medication filters + optional expandable search
      item(key = "mode_and_search") {
        val hasFilterStrip = uiState.lastTakenSummaries.isNotEmpty() || uiState.medicationFilterOptions.size > 1
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            HistoryViewModeToggle(
              viewMode = uiState.viewMode,
              onViewModeChange = onViewModeChange,
            )

            if (hasFilterStrip) {
              Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
              ) {
                MedicationFilterCollapseButton(
                  expanded = uiState.isFilterExpanded,
                  selectedMedication = uiState.selectedMedicationFilter,
                  onToggle = onToggleFilterExpanded,
                  onClearFilter = { onSelectMedicationFilter(null) },
                )
              }
            }
          }

          AnimatedVisibility(
            visible = showSearchField,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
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

              if (uiState.searchQuery.isNotBlank()) {
                Text(
                  text = "${uiState.filteredTotalCount} match${if (uiState.filteredTotalCount == 1) "" else "es"}",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }

          // Collapsible Last-Taken + Medication filter pill strip
          if (hasFilterStrip) {
            AnimatedVisibility(
              visible = uiState.isFilterExpanded,
              enter = expandVertically() + fadeIn(),
              exit = shrinkVertically() + fadeOut(),
            ) {
              CompactLastTakenFilterStrip(
                summaries = uiState.lastTakenSummaries,
                allMedicationNames = uiState.medicationFilterOptions,
                selectedMedication = uiState.selectedMedicationFilter,
                onSelectMedication = onSelectMedicationFilter,
              )
            }
          }
        }
      }

      when (uiState.viewMode) {
        HistoryViewMode.CALENDAR -> {
          item(key = "calendar_card") {
            HistoryCalendarCard(
              monthLabel = uiState.displayedMonthLabel,
              monthStats = uiState.monthStats,
              cells = uiState.calendarCells,
              showTodayJump = !uiState.isCurrentMonthDisplayed || !uiState.isTodaySelected,
              onPreviousMonth = { onStepMonth(-1L) },
              onNextMonth = { onStepMonth(1L) },
              onJumpToToday = onJumpToToday,
              onSelectDate = onSelectDate,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }

          item(key = "selected_day_header") {
            SelectedDayHeader(
              headerText = uiState.selectedDateHeader,
              logs = uiState.selectedDayLogs,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }

          if (uiState.selectedDayLogs.isEmpty()) {
            item(key = "selected_day_empty") {
              EmptySelectedDayCard(
                hasFilters = uiState.selectedMedicationFilter != null || uiState.searchQuery.isNotBlank(),
                latestMatchingDate = uiState.latestMatchingDate?.takeIf { it != uiState.selectedDate },
                onJumpToDate = onSelectDate,
                modifier = Modifier.padding(horizontal = 16.dp),
              )
            }
          } else {
            item(key = "selected_day_logs_card") {
              GroupedDayCard(
                logs = uiState.selectedDayLogs,
                onDeleteLog = onDeleteLog,
                modifier = Modifier.padding(horizontal = 16.dp),
              )
            }
          }
        }

        HistoryViewMode.LIST -> {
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
            items(
              items = uiState.dayGroups,
              key = { "group_${it.dateKey}" },
            ) { group ->
              Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                SelectedDayHeader(
                  headerText = group.dayHeader,
                  logs = group.logs,
                )
                GroupedDayCard(
                  logs = group.logs,
                  onDeleteLog = onDeleteLog,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HistoryViewModeToggle(
  viewMode: HistoryViewMode,
  onViewModeChange: (HistoryViewMode) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
  ) {
    Row(
      modifier = Modifier.padding(3.dp),
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      ViewModeTab(
        label = "Calendar",
        icon = Icons.Rounded.CalendarMonth,
        selected = viewMode == HistoryViewMode.CALENDAR,
        onClick = { onViewModeChange(HistoryViewMode.CALENDAR) },
      )
      ViewModeTab(
        label = "List",
        icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
        selected = viewMode == HistoryViewMode.LIST,
        onClick = { onViewModeChange(HistoryViewMode.LIST) },
      )
    }
  }
}

@Composable
private fun ViewModeTab(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(9.dp),
    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
    modifier = Modifier
      .clip(RoundedCornerShape(9.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun MedicationFilterCollapseButton(
  expanded: Boolean,
  selectedMedication: String?,
  onToggle: () -> Unit,
  onClearFilter: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val hasSelection = !selectedMedication.isNullOrBlank()
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (hasSelection) {
      MaterialTheme.colorScheme.primaryContainer
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    border = BorderStroke(
      width = 1.dp,
      color = if (hasSelection) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
      } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
      },
    ),
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onToggle),
  ) {
    Row(
      modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.FilterList,
        contentDescription = null,
        tint = if (hasSelection) {
          MaterialTheme.colorScheme.onPrimaryContainer
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = selectedMedication ?: "Filters",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (hasSelection) FontWeight.SemiBold else FontWeight.Medium,
        color = if (hasSelection) {
          MaterialTheme.colorScheme.onPrimaryContainer
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      if (hasSelection && !expanded) {
        Box(
          modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .clickable(onClick = onClearFilter),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Clear medication filter",
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(14.dp),
          )
        }
      }
      Icon(
        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
        contentDescription = if (expanded) "Collapse medication filters" else "Expand medication filters",
        tint = if (hasSelection) {
          MaterialTheme.colorScheme.onPrimaryContainer
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun CompactLastTakenFilterStrip(
  summaries: List<LastTakenSummary>,
  allMedicationNames: List<String>,
  selectedMedication: String?,
  onSelectMedication: (String?) -> Unit,
) {
  val summaryByLower = remember(summaries) {
    summaries.associateBy { it.medicationName.lowercase(Locale.getDefault()) }
  }
  val orderedNames = remember(summaries, allMedicationNames) {
    val fromSummaries = summaries.map { it.medicationName }
    val extras = allMedicationNames.filter { name ->
      !summaryByLower.containsKey(name.lowercase(Locale.getDefault()))
    }
    fromSummaries + extras
  }

  LazyRow(
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (orderedNames.size > 1) {
      item(key = "filter_all") {
        val isAll = selectedMedication == null
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isAll) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
          border = BorderStroke(
            width = if (isAll) 1.5.dp else 1.dp,
            color = if (isAll) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
          ),
          modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSelectMedication(null) },
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp),
          ) {
            Text(
              text = "All",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = if (isAll) FontWeight.Bold else FontWeight.Medium,
              color = if (isAll) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    items(
      items = orderedNames,
      key = { "pill_${it.lowercase(Locale.getDefault())}" },
    ) { medName ->
      val summary = summaryByLower[medName.lowercase(Locale.getDefault())]
      val isSelected = selectedMedication.equals(medName, ignoreCase = true)
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
          width = if (isSelected) 1.5.dp else 1.dp,
          color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        ),
        modifier = Modifier
          .height(44.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable { onSelectMedication(medName) },
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
          verticalArrangement = Arrangement.Center,
        ) {
          Text(
            text = medName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (summary != null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = summary.elapsedLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
              )
              if (!summary.lastInjectionSite.isNullOrBlank()) {
                Icon(
                  imageVector = Icons.Rounded.Vaccines,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(11.dp),
                )
                Text(
                  text = summary.lastInjectionSite,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HistoryCalendarCard(
  monthLabel: String,
  monthStats: CalendarMonthStats,
  cells: List<CalendarMonthCell>,
  showTodayJump: Boolean,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onJumpToToday: () -> Unit,
  onSelectDate: (LocalDate) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = MedNoticeColors.extended
  val weeks = remember(cells) { cells.chunked(7) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Month navigation header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onPreviousMonth,
          modifier = Modifier.size(34.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ChevronLeft,
            contentDescription = "Previous month",
          )
        }

        Column(
          modifier = Modifier.weight(1f),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = monthLabel,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            if (showTodayJump) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable(onClick = onJumpToToday),
              ) {
                Text(
                  text = "Today",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
          }

          val statsText = if (monthStats.activeDays == 0) {
            "No doses logged this month"
          } else {
            buildString {
              append("${monthStats.totalTaken} taken")
              if (monthStats.totalSkipped > 0) append(" · ${monthStats.totalSkipped} skipped")
              append(" · ${monthStats.activeDays} ${if (monthStats.activeDays == 1) "day" else "days"}")
            }
          }
          Text(
            text = statsText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        IconButton(
          onClick = onNextMonth,
          modifier = Modifier.size(34.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Next month",
          )
        }
      }

      // Weekday labels
      Row(modifier = Modifier.fillMaxWidth()) {
        HistoryCalendarCalculator.WEEKDAY_LABELS.forEach { dayLetter ->
          Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = dayLetter,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
          }
        }
      }

      // Calendar weeks grid
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        weeks.forEach { week ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            week.forEach { cell ->
              CalendarDayCell(
                cell = cell,
                onClick = { cell.date?.let(onSelectDate) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      // Compact color legend
      HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        modifier = Modifier.padding(top = 2.dp),
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LegendDot(color = extended.success, label = "Taken")
        LegendDot(color = MaterialTheme.colorScheme.primary, label = "Injection")
        LegendDot(color = extended.warning, label = "Skipped")
      }
    }
  }
}

@Composable
private fun CalendarDayCell(
  cell: CalendarMonthCell,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val date = cell.date
  if (date == null) {
    Spacer(modifier = modifier.height(42.dp))
    return
  }

  val extended = MedNoticeColors.extended
  val activity = cell.activity
  val hasLogs = activity != null && activity.totalCount > 0

  val containerColor = when {
    cell.isSelected -> MaterialTheme.colorScheme.primary
    cell.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    hasLogs -> MaterialTheme.colorScheme.surfaceContainerLow
    else -> Color.Transparent
  }

  val numberColor = when {
    cell.isSelected -> MaterialTheme.colorScheme.onPrimary
    cell.isToday -> MaterialTheme.colorScheme.primary
    hasLogs -> MaterialTheme.colorScheme.onSurface
    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
  }

  val borderModifier = if (cell.isToday && !cell.isSelected) {
    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(11.dp))
  } else {
    Modifier
  }

  Box(
    modifier = modifier
      .height(42.dp)
      .clip(RoundedCornerShape(11.dp))
      .background(containerColor)
      .then(borderModifier)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Text(
        text = date.dayOfMonth.toString(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = when {
          cell.isSelected || cell.isToday -> FontWeight.Bold
          hasLogs -> FontWeight.SemiBold
          else -> FontWeight.Normal
        },
        color = numberColor,
      )

      if (activity != null && activity.totalCount > 0) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (activity.takenCount > 0) {
            Box(
              modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(
                  if (cell.isSelected) MaterialTheme.colorScheme.onPrimary else extended.success,
                ),
            )
          }
          if (activity.hasInjection) {
            Box(
              modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(
                  if (cell.isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                  } else {
                    MaterialTheme.colorScheme.primary
                  },
                ),
            )
          }
          if (activity.skippedCount > 0) {
            Box(
              modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(
                  if (cell.isSelected) extended.warningContainer else extended.warning,
                ),
            )
          }
        }
      } else {
        Spacer(modifier = Modifier.height(5.dp))
      }
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier = Modifier
        .size(6.dp)
        .clip(CircleShape)
        .background(color),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun SelectedDayHeader(
  headerText: String,
  logs: List<DoseLogEntity>,
  modifier: Modifier = Modifier,
) {
  val takenCount = logs.count { it.status == DoseStatus.TAKEN }
  val skippedCount = logs.count { it.status == DoseStatus.SKIPPED }
  val tallyLabel = when {
    logs.isEmpty() -> "No doses"
    skippedCount == 0 -> "$takenCount taken"
    takenCount == 0 -> "$skippedCount skipped"
    else -> "$takenCount taken · $skippedCount skipped"
  }

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = headerText,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = tallyLabel,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun EmptySelectedDayCard(
  hasFilters: Boolean,
  latestMatchingDate: LocalDate?,
  onJumpToDate: (LocalDate) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = if (hasFilters) {
          "No matching doses on this day."
        } else {
          "No doses logged on this day."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
      )

      if (latestMatchingDate != null) {
        TextButton(
          onClick = { onJumpToDate(latestMatchingDate) },
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Text("Latest (${latestMatchingDate.format(dateFormatter)})")
        }
      }
    }
  }
}

@Composable
private fun GroupedDayCard(
  logs: List<DoseLogEntity>,
  onDeleteLog: (DoseLogEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column {
      logs.forEachIndexed { index, log ->
        CompactDoseRow(
          log = log,
          onDelete = { onDeleteLog(log) },
        )
        if (index < logs.lastIndex) {
          HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier.padding(start = 44.dp, end = 12.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun CompactDoseRow(
  log: DoseLogEntity,
  onDelete: () -> Unit,
) {
  val extended = MedNoticeColors.extended

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = 12.dp, top = 9.dp, bottom = 9.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = if (log.status == DoseStatus.TAKEN) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
      contentDescription = log.status.label,
      tint = if (log.status == DoseStatus.TAKEN) {
        extended.success
      } else {
        extended.warning
      },
      modifier = Modifier.size(20.dp),
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = log.medicationName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (log.dosage.isNotBlank()) {
          Text(
            text = log.dosage,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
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

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = buildString {
            append(ScheduleCalculator.formatTimeMillis(log.takenAtMillis))
            if (log.status == DoseStatus.SKIPPED) append(" · Skipped")
          },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!log.injectionSite.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = extended.warningContainer.copy(alpha = 0.85f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Vaccines,
                contentDescription = null,
                tint = extended.onWarningContainer,
                modifier = Modifier.size(11.dp),
              )
              Text(
                text = log.injectionSite,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = extended.onWarningContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      if (log.notes.isNotBlank()) {
        Text(
          text = log.notes,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    IconButton(
      onClick = onDelete,
      modifier = Modifier.size(34.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.DeleteOutline,
        contentDescription = "Delete entry",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "History — Calendar View")
@Composable
fun HistoryScreenPreview() {
  val zoneId = ZoneId.systemDefault()
  val today = LocalDate.of(2026, 12, 17)
  val month = YearMonth.of(2026, 12)

  fun epoch(day: Int, hour: Int, minute: Int): Long =
    LocalDate.of(2026, 12, day).atTime(hour, minute).atZone(zoneId).toInstant().toEpochMilli()

  val sampleLogs = listOf(
    DoseLogEntity(
      id = 1L,
      medicationName = "Advil (Ibuprofen)",
      dosage = "200 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.AS_NEEDED,
      takenAtMillis = epoch(17, 13, 15),
      notes = "Afternoon headache",
    ),
    DoseLogEntity(
      id = 2L,
      medicationName = "Weekly B12",
      dosage = "1 mL",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(17, 9, 0),
      injectionSite = "Right Stomach",
    ),
    DoseLogEntity(
      id = 3L,
      medicationName = "Lisinopril",
      dosage = "10 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(17, 8, 5),
    ),
    DoseLogEntity(
      id = 4L,
      medicationName = "Lisinopril",
      dosage = "10 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(16, 8, 10),
    ),
    DoseLogEntity(
      id = 5L,
      medicationName = "Vitamin D3",
      dosage = "2000 IU",
      status = DoseStatus.SKIPPED,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(15, 21, 30),
    ),
    DoseLogEntity(
      id = 6L,
      medicationName = "Lisinopril",
      dosage = "10 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(15, 8, 0),
    ),
    DoseLogEntity(
      id = 7L,
      medicationName = "Weekly B12",
      dosage = "1 mL",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(10, 9, 12),
      injectionSite = "Left Stomach",
    ),
    DoseLogEntity(
      id = 8L,
      medicationName = "Lisinopril",
      dosage = "10 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(12, 8, 4),
    ),
  )

  val activityByDate = HistoryCalendarCalculator.summarizeByDate(sampleLogs, zoneId)
  val cells = HistoryCalendarCalculator.buildMonthGrid(
    month = month,
    selectedDate = today,
    today = today,
    activityByDate = activityByDate,
  )
  val stats = HistoryCalendarCalculator.computeMonthStats(month, activityByDate)

  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      HistoryScreen(
        uiState = HistoryUiState(
          isLoading = false,
          viewMode = HistoryViewMode.CALENDAR,
          medicationFilterOptions = listOf("Advil (Ibuprofen)", "Lisinopril", "Vitamin D3", "Weekly B12"),
          lastTakenSummaries = listOf(
            LastTakenSummary("Advil (Ibuprofen)", "200 mg", epoch(17, 13, 15), "25m ago", "1:15 PM"),
            LastTakenSummary("Weekly B12", "1 mL", epoch(17, 9, 0), "4h ago", "9:00 AM", "Right Stomach"),
            LastTakenSummary("Lisinopril", "10 mg", epoch(17, 8, 5), "5h ago", "8:05 AM"),
          ),
          displayedMonth = month,
          displayedMonthLabel = "December 2026",
          selectedDate = today,
          selectedDateHeader = "Today · Thu, Dec 17",
          isTodaySelected = true,
          isCurrentMonthDisplayed = true,
          calendarCells = cells,
          monthStats = stats,
          selectedDayLogs = sampleLogs.take(3),
          latestMatchingDate = today,
          filteredTotalCount = sampleLogs.size,
          totalLoggedDays = 5,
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

@Preview(showBackground = true, showSystemUi = true, name = "History — Condensed List")
@Composable
fun HistoryListScreenPreview() {
  val zoneId = ZoneId.systemDefault()
  fun epoch(day: Int, hour: Int, minute: Int): Long =
    LocalDate.of(2026, 12, day).atTime(hour, minute).atZone(zoneId).toInstant().toEpochMilli()

  val day1Logs = listOf(
    DoseLogEntity(
      id = 1L,
      medicationName = "Advil (Ibuprofen)",
      dosage = "200 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.AS_NEEDED,
      takenAtMillis = epoch(17, 13, 15),
      notes = "Afternoon headache",
    ),
    DoseLogEntity(
      id = 2L,
      medicationName = "Weekly B12",
      dosage = "1 mL",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(17, 9, 0),
      injectionSite = "Right Stomach",
    ),
  )
  val day2Logs = listOf(
    DoseLogEntity(
      id = 3L,
      medicationName = "Lisinopril",
      dosage = "10 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(16, 8, 10),
    ),
  )

  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      HistoryScreen(
        uiState = HistoryUiState(
          isLoading = false,
          viewMode = HistoryViewMode.LIST,
          medicationFilterOptions = listOf("Advil (Ibuprofen)", "Lisinopril", "Weekly B12"),
          lastTakenSummaries = listOf(
            LastTakenSummary("Advil (Ibuprofen)", "200 mg", epoch(17, 13, 15), "25m ago", "1:15 PM"),
            LastTakenSummary("Weekly B12", "1 mL", epoch(17, 9, 0), "4h ago", "9:00 AM", "Right Stomach"),
          ),
          totalLoggedDays = 2,
          dayGroups = listOf(
            DayLogGroup("2026-12-17", "Today", day1Logs),
            DayLogGroup("2026-12-16", "Yesterday", day2Logs),
          ),
          allLogs = day1Logs + day2Logs,
        ),
        onSearchQueryChange = {},
        onSelectMedicationFilter = {},
        onDeleteLog = {},
        onOpenExport = {},
      )
    }
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "History — Collapsed Filters (Dark)")
@Composable
fun HistoryCollapsedFilterDarkPreview() {
  val zoneId = ZoneId.systemDefault()
  val today = LocalDate.of(2026, 12, 17)
  val month = YearMonth.of(2026, 12)

  fun epoch(day: Int, hour: Int, minute: Int): Long =
    LocalDate.of(2026, 12, day).atTime(hour, minute).atZone(zoneId).toInstant().toEpochMilli()

  val sampleLogs = listOf(
    DoseLogEntity(
      id = 1L,
      medicationName = "Lisinopril",
      dosage = "10 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(17, 12, 10),
    ),
    DoseLogEntity(
      id = 2L,
      medicationName = "Ozempic",
      dosage = "0.5 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = epoch(16, 19, 0),
      injectionSite = "Left Arm",
    ),
  )

  val activityByDate = HistoryCalendarCalculator.summarizeByDate(sampleLogs, zoneId)
  val cells = HistoryCalendarCalculator.buildMonthGrid(month, today, today, activityByDate)
  val stats = HistoryCalendarCalculator.computeMonthStats(month, activityByDate)

  MedNoticeTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.background) {
      HistoryScreen(
        uiState = HistoryUiState(
          isLoading = false,
          viewMode = HistoryViewMode.CALENDAR,
          isFilterExpanded = false,
          medicationFilterOptions = listOf("Lisinopril", "Ozempic"),
          lastTakenSummaries = listOf(
            LastTakenSummary("Lisinopril", "10 mg", epoch(17, 12, 10), "1h 51m ago", "12:10 PM"),
            LastTakenSummary("Ozempic", "0.5 mg", epoch(16, 19, 0), "1d ago", "Yesterday", "Left Arm"),
          ),
          displayedMonth = month,
          displayedMonthLabel = "December 2026",
          selectedDate = today,
          selectedDateHeader = "Today · Thu, Dec 17",
          isTodaySelected = true,
          isCurrentMonthDisplayed = true,
          calendarCells = cells,
          monthStats = stats,
          selectedDayLogs = sampleLogs.take(1),
          latestMatchingDate = today,
          filteredTotalCount = sampleLogs.size,
          totalLoggedDays = 2,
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
