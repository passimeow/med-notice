package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import java.time.ZoneId

enum class InjectionArea(val label: String, val pluralLabel: String) {
  ARM("Arm", "Arms"),
  LEG("Leg", "Legs"),
  STOMACH("Stomach", "Stomach"),
  OTHER("Other", "Other"),
}

enum class InjectionSide(val label: String) {
  LEFT("Left"),
  RIGHT("Right"),
  NONE("No side"),
}

data class ParsedInjectionSite(
  val area: InjectionArea,
  val customAreaName: String = "",
  val side: InjectionSide = InjectionSide.NONE,
) {
  val areaDisplayName: String
    get() = if (area == InjectionArea.OTHER && customAreaName.isNotBlank()) {
      customAreaName.trim()
    } else {
      area.label
    }
}

data class InjectionRotationInfo(
  val configuredSites: List<String>,
  val rotateSites: Boolean,
  val selectedArea: InjectionArea = InjectionArea.ARM,
  val customAreaName: String = "",
  val hasExplicitArea: Boolean = false,
  val lastSite: String?,
  val lastParsedSite: ParsedInjectionSite? = null,
  val lastInjectedAtMillis: Long?,
  val lastInjectedElapsedLabel: String?,
  val lastInjectedClockLabel: String? = null,
  val nextRecommendedSite: String?,
) {
  val activeAreaDisplayName: String
    get() = if (selectedArea == InjectionArea.OTHER && customAreaName.isNotBlank()) {
      customAreaName.trim()
    } else {
      selectedArea.label
    }

  val nextRecommendedSide: InjectionSide
    get() = nextRecommendedSite
      ?.let { InjectionSiteTracker.parseSite(it).side }
      ?.takeUnless { it == InjectionSide.NONE && selectedArea != InjectionArea.OTHER }
      ?: InjectionSide.LEFT

  fun reminderSummaryText(): String? {
    return when {
      rotateSites && !lastSite.isNullOrBlank() && !nextRecommendedSite.isNullOrBlank() ->
        "Last: $lastSite · Next: $nextRecommendedSite"
      !lastSite.isNullOrBlank() && !nextRecommendedSite.isNullOrBlank() && !lastSite.equals(nextRecommendedSite, ignoreCase = true) ->
        "Last: $lastSite · Site: $nextRecommendedSite"
      !lastSite.isNullOrBlank() ->
        "Last injection: $lastSite"
      !nextRecommendedSite.isNullOrBlank() ->
        if (rotateSites) "Suggested first site: $nextRecommendedSite" else "Injection site: $nextRecommendedSite"
      else -> null
    }
  }
}

object InjectionSiteTracker {
  private const val DELIMITER = "|"

  val commonSites: List<String> = listOf(
    "Left Arm",
    "Right Arm",
    "Left Leg",
    "Right Leg",
    "Left Stomach",
    "Right Stomach",
  )

  fun encodeSites(sites: List<String>): String {
    val cleaned = linkedSetOf<String>()
    for (site in sites) {
      val trimmed = site.replace(DELIMITER, "").trim()
      if (trimmed.isNotEmpty() && cleaned.none { it.equals(trimmed, ignoreCase = true) }) {
        cleaned += trimmed
      }
    }
    return cleaned.joinToString(DELIMITER)
  }

  fun decodeSites(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return raw.split(DELIMITER)
      .map { it.trim() }
      .filter { it.isNotEmpty() }
  }

  fun parseSite(raw: String): ParsedInjectionSite {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) {
      return ParsedInjectionSite(area = InjectionArea.ARM, side = InjectionSide.LEFT)
    }

    val lower = trimmed.lowercase()
    val (side, remainder) = when {
      lower.startsWith("left ") -> InjectionSide.LEFT to trimmed.substring(5).trim()
      lower.startsWith("right ") -> InjectionSide.RIGHT to trimmed.substring(6).trim()
      else -> InjectionSide.NONE to trimmed
    }

    return when (remainder.lowercase()) {
      "arm", "arms", "upper arm", "deltoid" -> ParsedInjectionSite(
        area = InjectionArea.ARM,
        side = side,
      )
      "leg", "legs", "thigh", "thighs", "upper leg" -> ParsedInjectionSite(
        area = InjectionArea.LEG,
        side = side,
      )
      "stomach", "abdomen", "belly", "tummy" -> ParsedInjectionSite(
        area = InjectionArea.STOMACH,
        side = side,
      )
      else -> ParsedInjectionSite(
        area = InjectionArea.OTHER,
        customAreaName = remainder,
        side = side,
      )
    }
  }

  fun formatSite(
    area: InjectionArea,
    customAreaName: String = "",
    side: InjectionSide = InjectionSide.LEFT,
  ): String {
    val base = if (area == InjectionArea.OTHER) {
      customAreaName.replace(DELIMITER, "").trim()
    } else {
      area.label
    }
    if (base.isEmpty()) return ""
    return when (side) {
      InjectionSide.LEFT -> "Left $base"
      InjectionSide.RIGHT -> "Right $base"
      InjectionSide.NONE -> base
    }
  }

  fun buildSitesForArea(
    area: InjectionArea,
    customAreaName: String = "",
    rotateSides: Boolean = true,
    preferredSide: InjectionSide = InjectionSide.LEFT,
  ): List<String> {
    val base = if (area == InjectionArea.OTHER) {
      customAreaName.replace(DELIMITER, "").trim()
    } else {
      area.label
    }
    if (base.isEmpty()) return emptyList()

    if (rotateSides && preferredSide != InjectionSide.NONE) {
      return if (preferredSide == InjectionSide.RIGHT) {
        listOf("Right $base", "Left $base")
      } else {
        listOf("Left $base", "Right $base")
      }
    }
    val single = formatSite(area, base, preferredSide)
    return if (single.isNotEmpty()) listOf(single) else emptyList()
  }

  fun isSameArea(
    first: ParsedInjectionSite,
    secondArea: InjectionArea,
    secondCustomName: String = "",
  ): Boolean {
    if (first.area != secondArea) return false
    if (first.area != InjectionArea.OTHER) return true
    return first.customAreaName.trim().equals(secondCustomName.trim(), ignoreCase = true)
  }

  fun formatConfiguredSummary(sites: List<String>, rotate: Boolean): String? {
    if (sites.isEmpty()) return null
    val parsed = sites.map { parseSite(it) }
    val allSameArea = parsed.all { isSameArea(it, parsed.first().area, parsed.first().customAreaName) }
    if (allSameArea && rotate && sites.size >= 2) {
      return "${parsed.first().areaDisplayName} (Left ↔ Right)"
    }
    return if (rotate && sites.size > 1) {
      "Rotates: ${sites.joinToString(" → ")}"
    } else if (rotate) {
      "Rotation site: ${sites.first()}"
    } else {
      "Site: ${sites.joinToString(", ")}"
    }
  }

  fun computeRotationInfo(
    medication: MedicationEntity,
    allLogs: List<DoseLogEntity>,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): InjectionRotationInfo? {
    if (medication.form != MedicationForm.INJECTION) return null

    val configured = decodeSites(medication.injectionSitesCsv)
    val lastSiteLog = allLogs
      .filter { log ->
        log.status == DoseStatus.TAKEN &&
          !log.injectionSite.isNullOrBlank() &&
          (
            log.medicationId == medication.id ||
              (log.medicationId == null && log.medicationName.equals(medication.name, ignoreCase = true))
            )
      }
      .maxByOrNull { it.takenAtMillis }

    val lastSite = lastSiteLog?.injectionSite?.trim()?.takeIf { it.isNotEmpty() }
    val lastParsed = lastSite?.let { parseSite(it) }

    val primaryParsed = configured.firstOrNull()?.let { parseSite(it) } ?: lastParsed
    val selectedArea = primaryParsed?.area ?: InjectionArea.ARM
    val customAreaName = if (selectedArea == InjectionArea.OTHER) {
      primaryParsed?.customAreaName.orEmpty()
    } else {
      ""
    }
    val hasExplicitArea = configured.isNotEmpty() || lastParsed != null

    val effectiveConfigured = configured.ifEmpty {
      if (lastParsed != null) {
        buildSitesForArea(
          area = selectedArea,
          customAreaName = customAreaName,
          rotateSides = medication.rotateInjectionSites || lastParsed.side != InjectionSide.NONE,
          preferredSide = lastParsed.side.takeUnless { it == InjectionSide.NONE } ?: InjectionSide.LEFT,
        )
      } else {
        emptyList()
      }
    }

    val effectiveRotate = medication.rotateInjectionSites || (configured.isEmpty() && lastParsed != null && lastParsed.side != InjectionSide.NONE)

    val nextRecommended = computeNextSite(
      configuredSites = effectiveConfigured,
      rotateSites = effectiveRotate,
      lastSite = lastSite,
    )
    val elapsedLabel = lastSiteLog?.let {
      DoseIntervalCalculator.formatRelativeElapsed(it.takenAtMillis, nowMillis, zoneId)
    }
    val clockLabel = lastSiteLog?.let {
      DoseIntervalCalculator.formatClockOrDateTime(it.takenAtMillis, nowMillis, zoneId)
    }

    return InjectionRotationInfo(
      configuredSites = configured,
      rotateSites = medication.rotateInjectionSites,
      selectedArea = selectedArea,
      customAreaName = customAreaName,
      hasExplicitArea = hasExplicitArea,
      lastSite = lastSite,
      lastParsedSite = lastParsed,
      lastInjectedAtMillis = lastSiteLog?.takenAtMillis,
      lastInjectedElapsedLabel = elapsedLabel,
      lastInjectedClockLabel = clockLabel,
      nextRecommendedSite = nextRecommended,
    )
  }

  fun computeNextSite(
    configuredSites: List<String>,
    rotateSites: Boolean,
    lastSite: String?,
  ): String? {
    if (configuredSites.isEmpty()) return null
    if (!rotateSites || configuredSites.size == 1) {
      return configuredSites.first()
    }
    if (lastSite.isNullOrBlank()) {
      return configuredSites.first()
    }
    val lastIndex = configuredSites.indexOfFirst { it.equals(lastSite.trim(), ignoreCase = true) }
    if (lastIndex >= 0) {
      return configuredSites[(lastIndex + 1) % configuredSites.size]
    }
    // Handle renamed area aliases (e.g. "Left Abdomen" -> "Right Stomach", "Left Thigh" -> "Right Leg")
    val parsedLast = parseSite(lastSite)
    val parsedConfigured = configuredSites.map { parseSite(it) }
    val aliasMatchIndex = parsedConfigured.indexOfFirst { candidate ->
      isSameArea(candidate, parsedLast.area, parsedLast.customAreaName) && candidate.side == parsedLast.side
    }
    return if (aliasMatchIndex >= 0) {
      configuredSites[(aliasMatchIndex + 1) % configuredSites.size]
    } else {
      configuredSites.first()
    }
  }
}
