package com.mednotice.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mednotice.app.ui.theme.MedNoticeColors
import com.mednotice.app.ui.theme.MedNoticeTheme
import com.mednotice.app.update.AppUpdateInfo
import com.mednotice.app.update.AppUpdateUiState
import com.mednotice.app.update.UpdateDownloadState
import com.mednotice.app.update.formatByteSize
import java.text.DateFormat
import java.util.Date

@Composable
fun AppUpdateBanner(
  updateState: AppUpdateUiState,
  onOpenDialog: () -> Unit,
  onPrimaryAction: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val update = updateState.availableUpdate ?: return
  val downloadState = updateState.downloadState

  val headline = when (downloadState) {
    is UpdateDownloadState.Downloading -> {
      val pct = downloadState.progressFraction?.let { " · ${(it * 100).toInt()}%" }.orEmpty()
      "Downloading v${update.versionDisplay}$pct"
    }
    is UpdateDownloadState.ReadyToInstall -> "Update v${update.versionDisplay} ready"
    is UpdateDownloadState.NeedsInstallPermission -> "Finish installing v${update.versionDisplay}"
    else -> "Update available · v${update.versionDisplay}"
  }

  val subtitle = when (downloadState) {
    is UpdateDownloadState.Downloading -> {
      val downloaded = formatByteSize(downloadState.downloadedBytes)
      val total = downloadState.totalBytes?.let { " / ${formatByteSize(it)}" }.orEmpty()
      "$downloaded$total downloaded"
    }
    is UpdateDownloadState.ReadyToInstall -> "Downloaded from GitHub. Tap Install to upgrade."
    is UpdateDownloadState.NeedsInstallPermission -> "Allow installs from Med Notice to apply update."
    is UpdateDownloadState.Failed -> downloadState.message
    UpdateDownloadState.Idle -> {
      val sizeSuffix = update.formattedSize?.let { " · $it" }.orEmpty()
      "New GitHub release ready$sizeSuffix. Tap to see what's new."
    }
  }

  val actionLabel = when (downloadState) {
    is UpdateDownloadState.Downloading -> "View"
    is UpdateDownloadState.ReadyToInstall -> "Install"
    is UpdateDownloadState.NeedsInstallPermission -> "Allow"
    else -> "Update"
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onOpenDialog),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(20.dp),
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = headline,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Button(
          onClick = onPrimaryAction,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
          )
        }

        if (downloadState !is UpdateDownloadState.Downloading) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(28.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Dismiss update banner",
              tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      if (downloadState is UpdateDownloadState.Downloading) {
        val fraction = downloadState.progressFraction
        if (fraction != null) {
          LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(4.dp)),
          )
        } else {
          LinearProgressIndicator(
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(4.dp)),
          )
        }
      }
    }
  }
}

@Composable
fun AppUpdateDialog(
  updateState: AppUpdateUiState,
  onDismiss: () -> Unit,
  onCheckNow: () -> Unit,
  onDownloadAndInstall: () -> Unit,
  onInstallDownloaded: () -> Unit,
  onCancelDownload: () -> Unit,
  onOpenInstallPermission: () -> Unit,
  onOpenGitHub: () -> Unit,
  onToggleAutoCheck: (Boolean) -> Unit,
  supportsDynamicColor: Boolean = false,
  dynamicColorEnabled: Boolean = false,
  onToggleDynamicColor: (Boolean) -> Unit = {},
  onPinHomeWidget: () -> Unit = {},
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    AppUpdateDialogContent(
      updateState = updateState,
      onDismiss = onDismiss,
      onCheckNow = onCheckNow,
      onDownloadAndInstall = onDownloadAndInstall,
      onInstallDownloaded = onInstallDownloaded,
      onCancelDownload = onCancelDownload,
      onOpenInstallPermission = onOpenInstallPermission,
      onOpenGitHub = onOpenGitHub,
      onToggleAutoCheck = onToggleAutoCheck,
      supportsDynamicColor = supportsDynamicColor,
      dynamicColorEnabled = dynamicColorEnabled,
      onToggleDynamicColor = onToggleDynamicColor,
      onPinHomeWidget = onPinHomeWidget,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
    )
  }
}

@Composable
fun AppUpdateDialogContent(
  updateState: AppUpdateUiState,
  onDismiss: () -> Unit,
  onCheckNow: () -> Unit,
  onDownloadAndInstall: () -> Unit,
  onInstallDownloaded: () -> Unit,
  onCancelDownload: () -> Unit,
  onOpenInstallPermission: () -> Unit,
  onOpenGitHub: () -> Unit,
  onToggleAutoCheck: (Boolean) -> Unit,
  supportsDynamicColor: Boolean = false,
  dynamicColorEnabled: Boolean = false,
  onToggleDynamicColor: (Boolean) -> Unit = {},
  onPinHomeWidget: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val extended = MedNoticeColors.extended
  val update = updateState.availableUpdate
  val downloadState = updateState.downloadState

  Surface(
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 6.dp,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(
              if (update != null) {
                MaterialTheme.colorScheme.primaryContainer
              } else {
                extended.successContainer
              }
            ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (update != null) Icons.Rounded.SystemUpdate else Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (update != null) MaterialTheme.colorScheme.primary else extended.success,
            modifier = Modifier.size(24.dp),
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (update != null) "Update Available" else "App Updates",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
          )
          val versionLine = if (update != null) {
            "v${updateState.currentVersionName}  →  v${update.versionDisplay}"
          } else {
            "Installed: v${updateState.currentVersionName}"
          }
          Text(
            text = versionLine,
            style = MaterialTheme.typography.labelLarge,
            color = if (update != null) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }

        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close",
          )
        }
      }

      // Main content
      if (update != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = update.releaseTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          update.formattedSize?.let { sizeLabel ->
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Text(
                text = sizeLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }

        // Release notes panel
        val cleanNotes = formatReleaseNotesForDisplay(update.releaseNotes)
        if (cleanNotes.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 180.dp),
          ) {
            Column(
              modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "WHAT'S NEW",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = cleanNotes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        // Download / Install state section
        when (downloadState) {
          is UpdateDownloadState.Downloading -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
              modifier = Modifier.fillMaxWidth(),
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
                  Text(
                    text = "Downloading APK…",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                  val progressLabel = buildString {
                    append(formatByteSize(downloadState.downloadedBytes))
                    downloadState.totalBytes?.let { append(" / ${formatByteSize(it)}") }
                    downloadState.progressFraction?.let { append(" · ${(it * 100).toInt()}%") }
                  }
                  Text(
                    text = progressLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
                val fraction = downloadState.progressFraction
                if (fraction != null) {
                  LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(6.dp)
                      .clip(RoundedCornerShape(4.dp)),
                  )
                } else {
                  LinearProgressIndicator(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(6.dp)
                      .clip(RoundedCornerShape(4.dp)),
                  )
                }
              }
            }

            OutlinedButton(
              onClick = onCancelDownload,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Cancel Download")
            }
          }

          is UpdateDownloadState.NeedsInstallPermission -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = extended.warningContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Security,
                  contentDescription = null,
                  tint = extended.onWarningContainer,
                )
                Text(
                  text = "APK downloaded. Allow \"Install unknown apps\" for Med Notice in Android settings, then return here to install.",
                  style = MaterialTheme.typography.bodySmall,
                  color = extended.onWarningContainer,
                )
              }
            }

            Button(
              onClick = onOpenInstallPermission,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.InstallMobile,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Allow & Install Update")
            }
          }

          is UpdateDownloadState.ReadyToInstall -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = extended.successContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = extended.success,
                )
                Text(
                  text = "${downloadState.fileName} is ready. Your medications and dose history will be kept.",
                  style = MaterialTheme.typography.bodySmall,
                  color = extended.onSuccessContainer,
                )
              }
            }

            Button(
              onClick = onInstallDownloaded,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.InstallMobile,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Install Update")
            }
          }

          is UpdateDownloadState.Failed -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                  text = downloadState.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }

            Button(
              onClick = onDownloadAndInstall,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Retry Download")
            }
          }

          UpdateDownloadState.Idle -> {
            Button(
              onClick = onDownloadAndInstall,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = if (update.apkDownloadUrl != null) {
                  Icons.Rounded.Download
                } else {
                  Icons.AutoMirrored.Rounded.OpenInNew
                },
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                if (update.apkDownloadUrl != null) {
                  "Download & Install"
                } else {
                  "Open Release on GitHub"
                }
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onOpenGitHub) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("View on GitHub")
          }

          TextButton(
            onClick = onCheckNow,
            enabled = !updateState.isChecking,
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (updateState.isChecking) "Checking…" else "Recheck")
          }
        }
      } else {
        // No update currently available (checking, up-to-date, or error)
        when {
          updateState.isChecking -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(22.dp),
                  strokeWidth = 2.5.dp,
                )
                Text(
                  text = "Checking GitHub Releases for updates…",
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
            }
          }

          updateState.lastCheckError != null -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                  text = updateState.lastCheckError,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }

          else -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = extended.successContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = "You're up to date",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = extended.onSuccessContainer,
                )
                val checkedLabel = updateState.lastCheckedAtMillis?.let { millis ->
                  "Last checked ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(millis))}"
                } ?: "Tap below to check GitHub for a newer release."
                Text(
                  text = checkedLabel,
                  style = MaterialTheme.typography.bodySmall,
                  color = extended.onSuccessContainer.copy(alpha = 0.85f),
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onOpenGitHub,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
          ) {
            Text("GitHub")
          }
          Button(
            onClick = onCheckNow,
            enabled = !updateState.isChecking,
            modifier = Modifier.weight(1.4f),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (updateState.isChecking) "Checking…" else "Check Now")
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Daily background update notification toggle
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
            text = "Check GitHub automatically and notify when a new release is posted.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = updateState.autoCheckEnabled,
          onCheckedChange = onToggleAutoCheck,
        )
      }

      if (supportsDynamicColor) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Wallpaper colors (Material You)",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text = "Adapt Med Notice's palette to match your Android wallpaper.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = dynamicColorEnabled,
            onCheckedChange = onToggleDynamicColor,
          )
        }
      }

      // 1-tap Home Screen Widget pinning
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Home screen widget",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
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
          Icon(
            imageVector = Icons.Rounded.Widgets,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Add")
        }
      }
    }
  }
}

internal fun formatReleaseNotesForDisplay(rawNotes: String): String {
  if (rawNotes.isBlank()) return ""
  return rawNotes
    .lineSequence()
    .map { line ->
      val trimmed = line.trim()
      when {
        trimmed.startsWith("### ") -> trimmed.removePrefix("### ").trim()
        trimmed.startsWith("## ") -> trimmed.removePrefix("## ").trim()
        trimmed.startsWith("# ") -> trimmed.removePrefix("# ").trim()
        trimmed.startsWith("- ") -> "• ${trimmed.removePrefix("- ").trim()}"
        trimmed.startsWith("* ") -> "• ${trimmed.removePrefix("* ").trim()}"
        else -> trimmed
      }.replace("**", "")
    }
    .filter { it.isNotBlank() }
    .joinToString("\n")
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun AppUpdateDialogAvailablePreview() {
  MedNoticeTheme {
    Box(
      modifier = Modifier
        .background(MaterialTheme.colorScheme.background)
        .padding(16.dp),
    ) {
      AppUpdateDialogContent(
        updateState = AppUpdateUiState(
          currentVersionName = "1.7",
          availableUpdate = AppUpdateInfo(
            tagName = "v1.8.0",
            versionDisplay = "1.8.0",
            releaseTitle = "Med Notice v1.8.0 — Refill Alerts & Dark Mode Polish",
            releaseNotes = """
              ## What's New
              - **Automatic refill alerts** before you run low on scheduled doses
              - **Improved Watch notifications** with clearer dosage labels
              - General stability and performance improvements
            """.trimIndent(),
            releaseUrl = "https://github.com/passimeow/med-notice/releases/tag/v1.8.0",
            apkDownloadUrl = "https://github.com/passimeow/med-notice/releases/download/v1.8.0/MedNotice-v1.8-debug.apk",
            apkFileName = "MedNotice-v1.8-debug.apk",
            apkSizeBytes = 19_922_944L,
            publishedAtIso = "2026-12-20T12:00:00Z",
          ),
          autoCheckEnabled = true,
        ),
        onDismiss = {},
        onCheckNow = {},
        onDownloadAndInstall = {},
        onInstallDownloaded = {},
        onCancelDownload = {},
        onOpenInstallPermission = {},
        onOpenGitHub = {},
        onToggleAutoCheck = {},
      )
    }
  }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun AppUpdateDialogDownloadingPreview() {
  MedNoticeTheme {
    Box(
      modifier = Modifier
        .background(MaterialTheme.colorScheme.background)
        .padding(16.dp),
    ) {
      AppUpdateDialogContent(
        updateState = AppUpdateUiState(
          currentVersionName = "1.7",
          availableUpdate = AppUpdateInfo(
            tagName = "v1.8.0",
            versionDisplay = "1.8.0",
            releaseTitle = "Med Notice v1.8.0",
            releaseNotes = "- In-app GitHub update installer\n- Bug fixes",
            releaseUrl = "https://github.com/passimeow/med-notice/releases/tag/v1.8.0",
            apkDownloadUrl = "https://github.com/passimeow/med-notice/releases/download/v1.8.0/MedNotice-v1.8-debug.apk",
            apkFileName = "MedNotice-v1.8-debug.apk",
            apkSizeBytes = 19_922_944L,
            publishedAtIso = "2026-12-20T12:00:00Z",
          ),
          downloadState = UpdateDownloadState.Downloading(
            downloadedBytes = 13_107_200L,
            totalBytes = 19_922_944L,
          ),
          autoCheckEnabled = true,
        ),
        onDismiss = {},
        onCheckNow = {},
        onDownloadAndInstall = {},
        onInstallDownloaded = {},
        onCancelDownload = {},
        onOpenInstallPermission = {},
        onOpenGitHub = {},
        onToggleAutoCheck = {},
      )
    }
  }
}
