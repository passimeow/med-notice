package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import java.time.ZoneId

data class InjectionRotationInfo(
  val configuredSites: List<String>,
  val rotateSites: Boolean,
  val lastSite: String?,
  val lastInjectedAtMillis: Long?,
  val lastInjectedElapsedLabel: String?,
  val nextRecommendedSite: String?,
) {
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
    "Left Abdomen",
    "Right Abdomen",
    "Left Thigh",
    "Right Thigh",
    "Left Glute",
    "Right Glute",
  )

  val rotationPresets: List<Pair<String, List<String>>> = listOf(
    "Arms (L / R)" to listOf("Left Arm", "Right Arm"),
    "Abdomen (L / R)" to listOf("Left Abdomen", "Right Abdomen"),
    "Thighs (L / R)" to listOf("Left Thigh", "Right Thigh"),
    "4-Site" to listOf("Left Abdomen", "Right Abdomen", "Left Thigh", "Right Thigh"),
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

  fun formatConfiguredSummary(sites: List<String>, rotate: Boolean): String? {
    if (sites.isEmpty()) return null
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
    val nextRecommended = computeNextSite(
      configuredSites = configured,
      rotateSites = medication.rotateInjectionSites,
      lastSite = lastSite,
    )
    val elapsedLabel = lastSiteLog?.let {
      DoseIntervalCalculator.formatRelativeElapsed(it.takenAtMillis, nowMillis, zoneId)
    }

    return InjectionRotationInfo(
      configuredSites = configured,
      rotateSites = medication.rotateInjectionSites,
      lastSite = lastSite,
      lastInjectedAtMillis = lastSiteLog?.takenAtMillis,
      lastInjectedElapsedLabel = elapsedLabel,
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
    return if (lastIndex >= 0) {
      configuredSites[(lastIndex + 1) % configuredSites.size]
    } else {
      configuredSites.first()
    }
  }
}
