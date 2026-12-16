package com.mednotice.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mednotice.app.domain.InjectionArea
import com.mednotice.app.domain.InjectionRotationInfo
import com.mednotice.app.domain.InjectionSide
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.ui.theme.MedNoticeColors

@Composable
fun LastAppliedSiteCallout(
  lastSite: String?,
  elapsedLabel: String?,
  clockLabel: String? = null,
  modifier: Modifier = Modifier,
) {
  if (lastSite.isNullOrBlank()) return

  val timeSubtitle = when {
    elapsedLabel != null && clockLabel != null && !elapsedLabel.startsWith("Yesterday") && elapsedLabel != clockLabel ->
      "$elapsedLabel ($clockLabel)"
    elapsedLabel != null -> elapsedLabel
    clockLabel != null -> clockLabel
    else -> null
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MedNoticeColors.extended.warningContainer,
    border = BorderStroke(1.dp, MedNoticeColors.extended.warning.copy(alpha = 0.35f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(MedNoticeColors.extended.warning.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Vaccines,
          contentDescription = null,
          tint = MedNoticeColors.extended.onWarningContainer,
          modifier = Modifier.size(20.dp),
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = "LAST APPLIED",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = MedNoticeColors.extended.onWarningContainer.copy(alpha = 0.8f),
        )
        Text(
          text = lastSite,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MedNoticeColors.extended.onWarningContainer,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (timeSubtitle != null) {
          Text(
            text = timeSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MedNoticeColors.extended.onWarningContainer.copy(alpha = 0.85f),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AreaAndSidePicker(
  selectedArea: InjectionArea,
  customAreaName: String,
  selectedSide: InjectionSide,
  isAreaPickerExpanded: Boolean,
  rotationInfo: InjectionRotationInfo?,
  onToggleAreaPickerExpanded: () -> Unit,
  onSelectArea: (InjectionArea) -> Unit,
  onCustomAreaNameChange: (String) -> Unit,
  onSelectSide: (InjectionSide) -> Unit,
  modifier: Modifier = Modifier,
) {
  val activeAreaLabel = if (selectedArea == InjectionArea.OTHER) {
    customAreaName.trim().ifEmpty { "Other area" }
  } else {
    selectedArea.label
  }

  val lastParsed = rotationInfo?.lastParsedSite
  val lastMatchesActiveArea = lastParsed != null &&
    InjectionSiteTracker.isSameArea(lastParsed, selectedArea, customAreaName)
  val suggestedSideForActiveArea = if (lastMatchesActiveArea && rotationInfo.rotateSites) {
    when (lastParsed.side) {
      InjectionSide.LEFT -> InjectionSide.RIGHT
      InjectionSide.RIGHT -> InjectionSide.LEFT
      InjectionSide.NONE -> null
    }
  } else {
    rotationInfo?.nextRecommendedSite?.let { site ->
      val parsed = InjectionSiteTracker.parseSite(site)
      if (InjectionSiteTracker.isSameArea(parsed, selectedArea, customAreaName)) parsed.side else null
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Locked Area Header Row — stays on selected area, with 1-tap Change button
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Injection area",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = activeAreaLabel,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        TextButton(
          onClick = onToggleAreaPickerExpanded,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.SwapHoriz,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.size(4.dp))
          Text(if (isAreaPickerExpanded) "Done" else "Change area")
        }
      }
    }

    if (isAreaPickerExpanded) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          InjectionArea.entries.forEach { area ->
            val isSelected = selectedArea == area
            FilterChip(
              selected = isSelected,
              onClick = { onSelectArea(area) },
              leadingIcon = if (isSelected) {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
              } else null,
              label = { Text(area.pluralLabel) },
            )
          }
        }

        if (selectedArea == InjectionArea.OTHER) {
          OutlinedTextField(
            value = customAreaName,
            onValueChange = onCustomAreaNameChange,
            label = { Text("Where else?") },
            placeholder = { Text("e.g., Hip, Glute, Shoulder") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    // Side Selector — always stays available on the chosen area
    Text(
      text = "Choose side for $activeAreaLabel",
      style = MaterialTheme.typography.labelLarge,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      listOf(InjectionSide.LEFT, InjectionSide.RIGHT).forEach { side ->
        val isSelected = selectedSide == side
        val wasLastTime = lastMatchesActiveArea && lastParsed.side == side
        val isSuggestedNext = suggestedSideForActiveArea == side && !wasLastTime

        val badgeText = when {
          isSuggestedNext -> "Suggested next"
          wasLastTime -> "Last time"
          else -> null
        }

        SideChoiceCard(
          sideLabel = side.label,
          areaLabel = activeAreaLabel,
          badgeText = badgeText,
          isLastTime = wasLastTime,
          isSelected = isSelected,
          onClick = { onSelectSide(side) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    if (selectedArea == InjectionArea.OTHER) {
      FilterChip(
        selected = selectedSide == InjectionSide.NONE,
        onClick = { onSelectSide(InjectionSide.NONE) },
        leadingIcon = if (selectedSide == InjectionSide.NONE) {
          { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
        } else null,
        label = { Text("No left/right side") },
      )
    }
  }
}

@Composable
private fun SideChoiceCard(
  sideLabel: String,
  areaLabel: String,
  badgeText: String?,
  isLastTime: Boolean,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val containerColor = when {
    isSelected -> MaterialTheme.colorScheme.primaryContainer
    else -> MaterialTheme.colorScheme.surfaceContainerLowest
  }
  val borderColor = when {
    isSelected -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.outlineVariant
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = containerColor,
    border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (isSelected) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
        }
        Text(
          text = sideLabel,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
      }
      Text(
        text = areaLabel,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isSelected) {
          MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (badgeText != null) {
        Spacer(modifier = Modifier.height(2.dp))
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = if (isLastTime) {
            MedNoticeColors.extended.warningContainer
          } else {
            MaterialTheme.colorScheme.primary
          },
        ) {
          Text(
            text = badgeText,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isLastTime) {
              MedNoticeColors.extended.onWarningContainer
            } else {
              MaterialTheme.colorScheme.onPrimary
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
    }
  }
}
