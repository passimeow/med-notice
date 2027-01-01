package com.mednotice.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.ui.theme.MedNoticeColors
import com.mednotice.app.ui.theme.MedNoticeTheme
import com.mednotice.app.ui.theme.PrimaryContainerLight
import com.mednotice.app.ui.theme.PrimaryLight
import com.mednotice.app.ui.theme.TertiaryContainerLight
import com.mednotice.app.ui.today.StatusPill
import com.mednotice.app.update.AppUpdateInfo
import com.mednotice.app.update.AppUpdateUiState
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  uiState: SettingsUiState,
  updateState: AppUpdateUiState,
  supportsDynamicColor: Boolean,
  dynamicColorEnabled: Boolean,
  lastBackupAtMillis: Long?,
  onBack: () -> Unit,
  onSelectDynamicColor: (Boolean) -> Unit,
  onBackupToStorage: () -> Unit,
  onImportFromStorage: () -> Unit,
  onShareBackupFile: () -> Unit,
  onOpenArchivedMedications: () -> Unit,
  onPinHomeWidget: () -> Unit,
  onOpenAppUpdates: () -> Unit,
  onToggleAutoCheckUpdates: (Boolean) -> Unit,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
  modifier: Modifier = Modifier,
) {
  val extended = MedNoticeColors.extended

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
            Text(
              text = "Med Notice v${updateState.currentVersionName}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
        ),
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Appearance — Broken-out App Color vs Wallpaper Color chooser
      SettingsSectionCard(
        icon = Icons.Rounded.Palette,
        title = "App Colors",
        subtitle = "Choose between Med Notice's signature palette or colors adapted from your Android wallpaper.",
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ColorThemeOptionCard(
            title = "App Colors",
            description = "Signature Teal & Coral",
            selected = !dynamicColorEnabled || !supportsDynamicColor,
            enabled = true,
            onClick = { onSelectDynamicColor(false) },
            swatchContent = {
              Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SwatchDot(PrimaryLight)
                SwatchDot(PrimaryContainerLight)
                SwatchDot(TertiaryContainerLight)
              }
            },
            modifier = Modifier.weight(1f),
          )
          ColorThemeOptionCard(
            title = "Wallpaper",
            description = if (supportsDynamicColor) "Material You dynamic" else "Requires Android 12+",
            selected = dynamicColorEnabled && supportsDynamicColor,
            enabled = supportsDynamicColor,
            onClick = { if (supportsDynamicColor) onSelectDynamicColor(true) },
            swatchContent = {
              Icon(
                imageVector = Icons.Rounded.Wallpaper,
                contentDescription = null,
                tint = if (dynamicColorEnabled && supportsDynamicColor) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp),
              )
            },
            modifier = Modifier.weight(1f),
          )
        }
      }

      // 2. Backup & Restore (Device storage & personal cloud via Android SAF)
      SettingsSectionCard(
        icon = Icons.Rounded.Backup,
        title = "Backup & Restore",
        subtitle = "Export a private JSON backup to device storage or your personal cloud (Google Drive, OneDrive, etc.) and import it on a new device.",
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            val medWord = if (uiState.totalMedicationsCount == 1) "medication" else "medications"
            val logWord = if (uiState.totalDoseLogsCount == 1) "dose log" else "dose logs"
            val archiveSuffix = if (uiState.archivedCount > 0) " (${uiState.archivedCount} archived)" else ""
            Text(
              text = "${uiState.totalMedicationsCount} $medWord$archiveSuffix · ${uiState.totalDoseLogsCount} $logWord",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            val backupMeta = lastBackupAtMillis?.let { millis ->
              "Last backed up ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))}"
            } ?: "Stored locally or in your personal cloud only — never uploaded to any Med Notice server."
            Text(
              text = backupMeta,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onBackupToStorage,
            modifier = Modifier.weight(1f),
            shape = CircleShape,
            contentPadding = PaddingValues(vertical = 10.dp),
          ) {
            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Back Up")
          }
          FilledTonalButton(
            onClick = onImportFromStorage,
            modifier = Modifier.weight(1f),
            shape = CircleShape,
            contentPadding = PaddingValues(vertical = 10.dp),
          ) {
            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Import")
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(
            onClick = onShareBackupFile,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Share Backup to Cloud App")
          }
        }
      }

      // 3. Archived Medications Manager (view all archived & permanently delete)
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(24.dp))
          .clickable(onClick = onOpenArchivedMedications),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Inventory2,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(22.dp),
            )
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Archived Medications",
                style = MaterialTheme.typography.titleMedium,
              )
              if (uiState.archivedCount > 0) {
                StatusPill(
                  text = "${uiState.archivedCount}",
                  containerColor = MaterialTheme.colorScheme.secondaryContainer,
                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
            Text(
              text = if (uiState.archivedCount == 0) {
                "No archived medications right now"
              } else {
                "View all archived medications, restore, or delete from archive"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Open archived medications",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 4. Home Screen Widget
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(MaterialTheme.colorScheme.tertiaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Widgets,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.size(22.dp),
            )
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Home Screen Widget",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Pin Upcoming Medications directly to your home screen.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          FilledTonalButton(
            onClick = onPinHomeWidget,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Text("Add")
          }
        }
      }

      // 5. App Updates (moved from Today top bar into Settings)
      val availableUpdate = updateState.availableUpdate
      SettingsSectionCard(
        icon = Icons.Rounded.SystemUpdate,
        title = "App Updates",
        subtitle = "Checks GitHub Releases for newer Med Notice APKs with in-place upgrades.",
        trailingBadge = if (availableUpdate != null) {
          {
            StatusPill(
              text = "v${availableUpdate.versionDisplay} available",
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        } else {
          {
            StatusPill(
              text = "v${updateState.currentVersionName}",
              containerColor = extended.successContainer,
              contentColor = extended.onSuccessContainer,
            )
          }
        },
      ) {
        Button(
          onClick = onOpenAppUpdates,
          modifier = Modifier.fillMaxWidth(),
          shape = CircleShape,
          contentPadding = PaddingValues(vertical = 10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            if (availableUpdate != null) {
              "View & Install Update (v${availableUpdate.versionDisplay})"
            } else {
              "Check for App Updates"
            }
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Daily update notifications",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text = "Notify automatically when a new GitHub release is posted.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = updateState.autoCheckEnabled,
            onCheckedChange = onToggleAutoCheckUpdates,
          )
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }
}

@Composable
private fun SettingsSectionCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  trailingBadge: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (trailingBadge != null) {
              Spacer(modifier = Modifier.width(8.dp))
              trailingBadge()
            }
          }
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      content()
    }
  }
}

@Composable
private fun ColorThemeOptionCard(
  title: String,
  description: String,
  selected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  swatchContent: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = when {
      selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
      enabled -> MaterialTheme.colorScheme.surfaceContainerLow
      else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
    },
    border = BorderStroke(
      width = if (selected) 2.dp else 1.dp,
      color = if (selected) {
        MaterialTheme.colorScheme.primary
      } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
      },
    ),
    modifier = modifier
      .clip(RoundedCornerShape(18.dp))
      .clickable(enabled = enabled, onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        swatchContent()
        if (selected) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = "Selected",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun SwatchDot(color: Color) {
  Box(
    modifier = Modifier
      .size(16.dp)
      .clip(CircleShape)
      .background(color),
  )
}

@Preview(showBackground = true, showSystemUi = true, name = "Settings Screen")
@Composable
fun SettingsScreenPreview() {
  MedNoticeTheme {
    SettingsScreen(
      uiState = SettingsUiState(
        isLoading = false,
        totalMedicationsCount = 6,
        activeMedicationsCount = 3,
        pausedMedicationsCount = 1,
        archivedMedications = listOf(
          ArchivedMedicationItem(
            medWithSchedules = com.mednotice.app.data.local.MedicationWithSchedules(
              medication = com.mednotice.app.data.local.MedicationEntity(
                id = 1L,
                name = "Amoxicillin",
                dosage = "500 mg",
                isActive = false,
                isArchived = true,
              ),
              schedules = emptyList(),
            ),
            scheduleSummary = "Every day · 8:00 AM",
            lastTakenSummary = "Last taken Dec 18, 2026",
            totalDoseLogsCount = 20,
            archivedDateLabel = "Archived Dec 19, 2026",
          ),
          ArchivedMedicationItem(
            medWithSchedules = com.mednotice.app.data.local.MedicationWithSchedules(
              medication = com.mednotice.app.data.local.MedicationEntity(
                id = 2L,
                name = "Ozempic",
                dosage = "0.5 mg",
                isActive = false,
                isArchived = true,
              ),
              schedules = emptyList(),
            ),
            scheduleSummary = "Fri · 7:00 PM",
            lastTakenSummary = "Last taken Dec 11, 2026",
            totalDoseLogsCount = 8,
            archivedDateLabel = "Archived Dec 15, 2026",
          ),
        ),
        totalDoseLogsCount = 42,
      ),
      updateState = AppUpdateUiState(
        currentVersionName = "2.2",
        availableUpdate = AppUpdateInfo(
          tagName = "v2.3.0",
          versionDisplay = "2.3.0",
          releaseTitle = "Med Notice v2.3",
          releaseNotes = "",
          releaseUrl = "",
          apkDownloadUrl = null,
          apkFileName = null,
          apkSizeBytes = null,
          publishedAtIso = null,
        ),
        autoCheckEnabled = true,
      ),
      supportsDynamicColor = true,
      dynamicColorEnabled = false,
      lastBackupAtMillis = 1798740000000L,
      onBack = {},
      onSelectDynamicColor = {},
      onBackupToStorage = {},
      onImportFromStorage = {},
      onShareBackupFile = {},
      onOpenArchivedMedications = {},
      onPinHomeWidget = {},
      onOpenAppUpdates = {},
      onToggleAutoCheckUpdates = {},
    )
  }
}
