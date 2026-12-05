package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class InjectionSiteTrackerTest {

  private val zone = ZoneId.of("America/Chicago")

  @Test
  fun encodeAndDecodeDeduplicatesCaseInsensitivelyAndStripsDelimiter() {
    val encoded = InjectionSiteTracker.encodeSites(
      listOf(" Left Arm ", "Right Arm", "left arm", "Upper | Thigh", "")
    )
    assertEquals("Left Arm|Right Arm|Upper  Thigh", encoded)
    assertEquals(listOf("Left Arm", "Right Arm", "Upper  Thigh"), InjectionSiteTracker.decodeSites(encoded))
  }

  @Test
  fun rotationAlternatesWeeklyArmsAndWrapsAround() {
    val now = ZonedDateTime.of(2026, 12, 4, 19, 0, 0, 0, zone)
    val injectable = MedicationEntity(
      id = 10L,
      name = "Weekly B12",
      dosage = "1 mL",
      form = MedicationForm.INJECTION,
      type = MedicationType.SCHEDULED,
      injectionSitesCsv = "Left Arm|Right Arm",
      rotateInjectionSites = true,
    )

    // No prior doses -> recommends first site
    val firstInfo = InjectionSiteTracker.computeRotationInfo(injectable, emptyList(), now.toInstant().toEpochMilli(), zone)!!
    assertNull(firstInfo.lastSite)
    assertEquals("Left Arm", firstInfo.nextRecommendedSite)
    assertEquals("Suggested first site: Left Arm", firstInfo.reminderSummaryText())

    // After Left Arm -> recommends Right Arm
    val week1Log = DoseLogEntity(
      id = 1L,
      medicationId = 10L,
      medicationName = "Weekly B12",
      dosage = "1 mL",
      status = DoseStatus.TAKEN,
      takenAtMillis = now.minusDays(7).toInstant().toEpochMilli(),
      injectionSite = "Left Arm",
    )
    val secondInfo = InjectionSiteTracker.computeRotationInfo(injectable, listOf(week1Log), now.toInstant().toEpochMilli(), zone)!!
    assertEquals("Left Arm", secondInfo.lastSite)
    assertEquals("Right Arm", secondInfo.nextRecommendedSite)
    assertEquals("Last: Left Arm · Next: Right Arm", secondInfo.reminderSummaryText())

    // After Right Arm -> wraps back to Left Arm
    val week2Log = week1Log.copy(
      id = 2L,
      takenAtMillis = now.minusHours(1).toInstant().toEpochMilli(),
      injectionSite = "Right Arm",
    )
    val thirdInfo = InjectionSiteTracker.computeRotationInfo(injectable, listOf(week1Log, week2Log), now.toInstant().toEpochMilli(), zone)!!
    assertEquals("Right Arm", thirdInfo.lastSite)
    assertEquals("Left Arm", thirdInfo.nextRecommendedSite)
  }

  @Test
  fun fourSiteRotationCyclesInConfiguredOrder() {
    val sites = listOf("Left Abdomen", "Right Abdomen", "Left Thigh", "Right Thigh")
    assertEquals("Right Abdomen", InjectionSiteTracker.computeNextSite(sites, true, "Left Abdomen"))
    assertEquals("Left Thigh", InjectionSiteTracker.computeNextSite(sites, true, "Right Abdomen"))
    assertEquals("Right Thigh", InjectionSiteTracker.computeNextSite(sites, true, "Left Thigh"))
    assertEquals("Left Abdomen", InjectionSiteTracker.computeNextSite(sites, true, "Right Thigh"))
    assertEquals("Left Abdomen", InjectionSiteTracker.computeNextSite(sites, true, "Custom Spot"))
  }

  @Test
  fun fixedSiteDoesNotRotateAndNonInjectableReturnsNull() {
    val nowMillis = ZonedDateTime.of(2026, 12, 4, 19, 0, 0, 0, zone).toInstant().toEpochMilli()
    val fixedInjectable = MedicationEntity(
      id = 11L,
      name = "Daily Shot",
      dosage = "0.5 mL",
      form = MedicationForm.INJECTION,
      injectionSitesCsv = "Left Abdomen",
      rotateInjectionSites = false,
    )
    val log = DoseLogEntity(
      id = 1L,
      medicationId = 11L,
      medicationName = "Daily Shot",
      dosage = "0.5 mL",
      status = DoseStatus.TAKEN,
      takenAtMillis = nowMillis - 86_400_000L,
      injectionSite = "Left Abdomen",
    )
    val info = InjectionSiteTracker.computeRotationInfo(fixedInjectable, listOf(log), nowMillis, zone)!!
    assertEquals("Left Abdomen", info.lastSite)
    assertEquals("Left Abdomen", info.nextRecommendedSite)
    assertEquals("Last injection: Left Abdomen", info.reminderSummaryText())

    val tablet = fixedInjectable.copy(form = MedicationForm.TABLET)
    assertNull(InjectionSiteTracker.computeRotationInfo(tablet, listOf(log), nowMillis, zone))
  }

  @Test
  fun skippedLogsDoNotAdvanceRotation() {
    val nowMillis = ZonedDateTime.of(2026, 12, 4, 19, 0, 0, 0, zone).toInstant().toEpochMilli()
    val injectable = MedicationEntity(
      id = 12L,
      name = "Weekly Shot",
      dosage = "1 mL",
      form = MedicationForm.INJECTION,
      injectionSitesCsv = "Left Arm|Right Arm",
      rotateInjectionSites = true,
    )
    val skippedLog = DoseLogEntity(
      id = 1L,
      medicationId = 12L,
      medicationName = "Weekly Shot",
      dosage = "1 mL",
      status = DoseStatus.SKIPPED,
      takenAtMillis = nowMillis - 3_600_000L,
      injectionSite = "Left Arm",
    )
    val info = InjectionSiteTracker.computeRotationInfo(injectable, listOf(skippedLog), nowMillis, zone)!!
    assertNull(info.lastSite)
    assertEquals("Left Arm", info.nextRecommendedSite)
  }
}
