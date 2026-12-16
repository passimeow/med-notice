package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
  fun parseAndFormatAreasSupportArmLegStomachAndCustomOther() {
    assertEquals(ParsedInjectionSite(InjectionArea.ARM, side = InjectionSide.LEFT), InjectionSiteTracker.parseSite("Left Arm"))
    assertEquals(ParsedInjectionSite(InjectionArea.LEG, side = InjectionSide.RIGHT), InjectionSiteTracker.parseSite("Right Leg"))
    assertEquals(ParsedInjectionSite(InjectionArea.LEG, side = InjectionSide.LEFT), InjectionSiteTracker.parseSite("Left Thigh"))
    assertEquals(ParsedInjectionSite(InjectionArea.STOMACH, side = InjectionSide.LEFT), InjectionSiteTracker.parseSite("Left Stomach"))
    assertEquals(ParsedInjectionSite(InjectionArea.STOMACH, side = InjectionSide.RIGHT), InjectionSiteTracker.parseSite("Right Abdomen"))
    assertEquals(ParsedInjectionSite(InjectionArea.OTHER, "Hip", InjectionSide.LEFT), InjectionSiteTracker.parseSite("Left Hip"))
    assertEquals(ParsedInjectionSite(InjectionArea.OTHER, "Lower Back", InjectionSide.NONE), InjectionSiteTracker.parseSite("Lower Back"))

    assertEquals("Left Stomach", InjectionSiteTracker.formatSite(InjectionArea.STOMACH, side = InjectionSide.LEFT))
    assertEquals("Right Leg", InjectionSiteTracker.formatSite(InjectionArea.LEG, side = InjectionSide.RIGHT))
    assertEquals("Left Hip", InjectionSiteTracker.formatSite(InjectionArea.OTHER, "Hip", InjectionSide.LEFT))
    assertEquals("Lower Back", InjectionSiteTracker.formatSite(InjectionArea.OTHER, "Lower Back", InjectionSide.NONE))
  }

  @Test
  fun buildSitesForAreaStaysOnSelectedAreaAndAlternatesSides() {
    assertEquals(
      listOf("Left Stomach", "Right Stomach"),
      InjectionSiteTracker.buildSitesForArea(InjectionArea.STOMACH, rotateSides = true, preferredSide = InjectionSide.LEFT),
    )
    assertEquals(
      listOf("Right Leg", "Left Leg"),
      InjectionSiteTracker.buildSitesForArea(InjectionArea.LEG, rotateSides = true, preferredSide = InjectionSide.RIGHT),
    )
    assertEquals(
      listOf("Hip"),
      InjectionSiteTracker.buildSitesForArea(InjectionArea.OTHER, "Hip", rotateSides = false, preferredSide = InjectionSide.NONE),
    )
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

    val firstInfo = InjectionSiteTracker.computeRotationInfo(injectable, emptyList(), now.toInstant().toEpochMilli(), zone)!!
    assertNull(firstInfo.lastSite)
    assertEquals(InjectionArea.ARM, firstInfo.selectedArea)
    assertTrue(firstInfo.hasExplicitArea)
    assertEquals("Left Arm", firstInfo.nextRecommendedSite)
    assertEquals(InjectionSide.LEFT, firstInfo.nextRecommendedSide)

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
    assertEquals(InjectionSide.RIGHT, secondInfo.nextRecommendedSide)
    assertEquals("Last: Left Arm · Next: Right Arm", secondInfo.reminderSummaryText())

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
  fun stomachAreaHandlesLegacyAbdomenLogAliasCleanly() {
    val now = ZonedDateTime.of(2026, 12, 16, 11, 0, 0, 0, zone)
    val injectable = MedicationEntity(
      id = 15L,
      name = "Weekly Shot",
      dosage = "0.5 mL",
      form = MedicationForm.INJECTION,
      injectionSitesCsv = "Left Stomach|Right Stomach",
      rotateInjectionSites = true,
    )
    val legacyLog = DoseLogEntity(
      id = 1L,
      medicationId = 15L,
      medicationName = "Weekly Shot",
      dosage = "0.5 mL",
      status = DoseStatus.TAKEN,
      takenAtMillis = now.minusDays(7).toInstant().toEpochMilli(),
      injectionSite = "Left Abdomen",
    )
    val info = InjectionSiteTracker.computeRotationInfo(injectable, listOf(legacyLog), now.toInstant().toEpochMilli(), zone)!!
    assertEquals(InjectionArea.STOMACH, info.selectedArea)
    assertEquals("Left Abdomen", info.lastSite)
    assertEquals("Right Stomach", info.nextRecommendedSite)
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
      injectionSitesCsv = "Left Stomach",
      rotateInjectionSites = false,
    )
    val log = DoseLogEntity(
      id = 1L,
      medicationId = 11L,
      medicationName = "Daily Shot",
      dosage = "0.5 mL",
      status = DoseStatus.TAKEN,
      takenAtMillis = nowMillis - 86_400_000L,
      injectionSite = "Left Stomach",
    )
    val info = InjectionSiteTracker.computeRotationInfo(fixedInjectable, listOf(log), nowMillis, zone)!!
    assertEquals("Left Stomach", info.lastSite)
    assertEquals("Left Stomach", info.nextRecommendedSite)
    assertEquals("Last injection: Left Stomach", info.reminderSummaryText())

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
