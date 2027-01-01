package com.mednotice.app.backup

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.PrnReminderRecord
import com.mednotice.app.update.SimpleJson
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Dependency-free, deterministic RFC 8259 JSON encoder and decoder for Med Notice backups.
 * Produces human-readable UTF-8 JSON suitable for device storage or personal cloud drives.
 */
object BackupSerializer {

  private val fileDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

  fun suggestedFileName(
    exportedAtMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): String {
    val date = Instant.ofEpochMilli(exportedAtMillis).atZone(zoneId).toLocalDate()
    return "med-notice-backup-${date.format(fileDateFormatter)}.json"
  }

  fun encode(payload: MedNoticeBackupPayload): String {
    val sb = StringBuilder(4096)
    sb.append("{\n")
    appendKeyValue(sb, 1, "format", payload.format, trailingComma = true)
    appendKeyValue(sb, 1, "schemaVersion", payload.schemaVersion, trailingComma = true)
    appendKeyValue(sb, 1, "appVersionName", payload.appVersionName, trailingComma = true)
    appendKeyValue(sb, 1, "exportedAtMillis", payload.exportedAtMillis, trailingComma = true)

    // Preferences
    indent(sb, 1).append("\"preferences\": {\n")
    appendKeyValue(sb, 2, "dynamicColorEnabled", payload.preferences.dynamicColorEnabled, trailingComma = true)
    appendKeyValue(sb, 2, "autoCheckUpdates", payload.preferences.autoCheckUpdates, trailingComma = true)
    appendKeyValue(sb, 2, "historyFilterExpanded", payload.preferences.historyFilterExpanded, trailingComma = false)
    indent(sb, 1).append("},\n")

    // Medications
    indent(sb, 1).append("\"medications\": [")
    if (payload.medications.isNotEmpty()) sb.append('\n')
    payload.medications.forEachIndexed { idx, med ->
      indent(sb, 2).append("{\n")
      appendKeyValue(sb, 3, "id", med.id, trailingComma = true)
      appendKeyValue(sb, 3, "name", med.name, trailingComma = true)
      appendKeyValue(sb, 3, "dosage", med.dosage, trailingComma = true)
      appendKeyValue(sb, 3, "form", med.form.name, trailingComma = true)
      appendKeyValue(sb, 3, "type", med.type.name, trailingComma = true)
      appendKeyValue(sb, 3, "minIntervalHours", med.minIntervalHours, trailingComma = true)
      appendKeyValue(sb, 3, "instructions", med.instructions, trailingComma = true)
      appendKeyValue(sb, 3, "colorTag", med.colorTag, trailingComma = true)
      appendKeyValue(sb, 3, "isActive", med.isActive, trailingComma = true)
      appendKeyValue(sb, 3, "createdAtMillis", med.createdAtMillis, trailingComma = true)
      appendKeyValue(sb, 3, "injectionSitesCsv", med.injectionSitesCsv, trailingComma = true)
      appendKeyValue(sb, 3, "rotateInjectionSites", med.rotateInjectionSites, trailingComma = true)
      appendKeyValue(sb, 3, "isArchived", med.isArchived, trailingComma = true)
      appendKeyValue(sb, 3, "archivedAtMillis", med.archivedAtMillis, trailingComma = false)
      indent(sb, 2).append(if (idx == payload.medications.lastIndex) "}\n" else "},\n")
    }
    if (payload.medications.isNotEmpty()) indent(sb, 1)
    sb.append("],\n")

    // Schedules
    indent(sb, 1).append("\"schedules\": [")
    if (payload.schedules.isNotEmpty()) sb.append('\n')
    payload.schedules.forEachIndexed { idx, sched ->
      indent(sb, 2).append("{\n")
      appendKeyValue(sb, 3, "id", sched.id, trailingComma = true)
      appendKeyValue(sb, 3, "medicationId", sched.medicationId, trailingComma = true)
      appendKeyValue(sb, 3, "hour", sched.hour, trailingComma = true)
      appendKeyValue(sb, 3, "minute", sched.minute, trailingComma = true)
      appendKeyValue(sb, 3, "daysOfWeekMask", sched.daysOfWeekMask, trailingComma = true)
      appendKeyValue(sb, 3, "isEnabled", sched.isEnabled, trailingComma = false)
      indent(sb, 2).append(if (idx == payload.schedules.lastIndex) "}\n" else "},\n")
    }
    if (payload.schedules.isNotEmpty()) indent(sb, 1)
    sb.append("],\n")

    // Dose Logs
    indent(sb, 1).append("\"doseLogs\": [")
    if (payload.doseLogs.isNotEmpty()) sb.append('\n')
    payload.doseLogs.forEachIndexed { idx, log ->
      indent(sb, 2).append("{\n")
      appendKeyValue(sb, 3, "id", log.id, trailingComma = true)
      appendKeyValue(sb, 3, "medicationId", log.medicationId, trailingComma = true)
      appendKeyValue(sb, 3, "scheduleId", log.scheduleId, trailingComma = true)
      appendKeyValue(sb, 3, "medicationName", log.medicationName, trailingComma = true)
      appendKeyValue(sb, 3, "dosage", log.dosage, trailingComma = true)
      appendKeyValue(sb, 3, "status", log.status.name, trailingComma = true)
      appendKeyValue(sb, 3, "logSource", log.logSource.name, trailingComma = true)
      appendKeyValue(sb, 3, "scheduledDateKey", log.scheduledDateKey, trailingComma = true)
      appendKeyValue(sb, 3, "scheduledTimeMillis", log.scheduledTimeMillis, trailingComma = true)
      appendKeyValue(sb, 3, "takenAtMillis", log.takenAtMillis, trailingComma = true)
      appendKeyValue(sb, 3, "notes", log.notes, trailingComma = true)
      appendKeyValue(sb, 3, "injectionSite", log.injectionSite, trailingComma = false)
      indent(sb, 2).append(if (idx == payload.doseLogs.lastIndex) "}\n" else "},\n")
    }
    if (payload.doseLogs.isNotEmpty()) indent(sb, 1)
    sb.append("],\n")

    // PRN Reminders
    indent(sb, 1).append("\"prnReminders\": [")
    if (payload.prnReminders.isNotEmpty()) sb.append('\n')
    payload.prnReminders.forEachIndexed { idx, prn ->
      indent(sb, 2).append("{\n")
      appendKeyValue(sb, 3, "medicationId", prn.medicationId, trailingComma = true)
      appendKeyValue(sb, 3, "medicationName", prn.medicationName, trailingComma = true)
      appendKeyValue(sb, 3, "dosage", prn.dosage, trailingComma = true)
      appendKeyValue(sb, 3, "triggerAtMillis", prn.triggerAtMillis, trailingComma = true)
      appendKeyValue(sb, 3, "createdAtMillis", prn.createdAtMillis, trailingComma = false)
      indent(sb, 2).append(if (idx == payload.prnReminders.lastIndex) "}\n" else "},\n")
    }
    if (payload.prnReminders.isNotEmpty()) indent(sb, 1)
    sb.append("]\n")

    sb.append("}\n")
    return sb.toString()
  }

  fun decode(rawJson: String): Result<MedNoticeBackupPayload> {
    return runCatching {
      val trimmed = rawJson.trimStart('\uFEFF').trim()
      if (trimmed.isEmpty()) {
        throw IllegalArgumentException("Selected file is empty.")
      }
      val root = SimpleJson.parseObject(trimmed)
        ?: throw IllegalArgumentException("Backup file is not a valid JSON object.")

      val format = root.stringOrNull("format")
      if (format != MedNoticeBackupPayload.FORMAT_ID) {
        throw IllegalArgumentException("This file is not a Med Notice backup.")
      }

      val schemaVersion = root.intOrNull("schemaVersion") ?: 0
      if (schemaVersion < 1 || schemaVersion > MedNoticeBackupPayload.CURRENT_SCHEMA_VERSION) {
        throw IllegalArgumentException(
          "Unsupported backup version ($schemaVersion). Update Med Notice to the latest version and try again."
        )
      }

      val appVersionName = root.stringOrNull("appVersionName").orEmpty()
      val exportedAtMillis = root.longOrNull("exportedAtMillis") ?: System.currentTimeMillis()

      val prefsObj = root.objectOrNull("preferences")
      val preferences = BackupPreferences(
        dynamicColorEnabled = prefsObj?.boolOrNull("dynamicColorEnabled") ?: false,
        autoCheckUpdates = prefsObj?.boolOrNull("autoCheckUpdates") ?: true,
        historyFilterExpanded = prefsObj?.boolOrNull("historyFilterExpanded") ?: true,
      )

      val medications = root.objectList("medications").mapNotNull { obj ->
        val name = obj.stringOrNull("name")?.trim().orEmpty()
        if (name.isEmpty()) return@mapNotNull null
        val isArchived = obj.boolOrNull("isArchived") ?: false
        val isActive = if (isArchived) false else (obj.boolOrNull("isActive") ?: true)
        MedicationEntity(
          id = obj.longOrNull("id") ?: 0L,
          name = name,
          dosage = obj.stringOrNull("dosage").orEmpty(),
          form = parseEnum(obj.stringOrNull("form"), MedicationForm.OTHER),
          type = parseEnum(obj.stringOrNull("type"), MedicationType.SCHEDULED),
          minIntervalHours = obj.intOrNull("minIntervalHours"),
          instructions = obj.stringOrNull("instructions").orEmpty(),
          colorTag = (obj.intOrNull("colorTag") ?: 0).coerceAtLeast(0),
          isActive = isActive,
          createdAtMillis = obj.longOrNull("createdAtMillis") ?: exportedAtMillis,
          injectionSitesCsv = obj.stringOrNull("injectionSitesCsv").orEmpty(),
          rotateInjectionSites = obj.boolOrNull("rotateInjectionSites") ?: false,
          isArchived = isArchived,
          archivedAtMillis = if (isArchived) obj.longOrNull("archivedAtMillis") else null,
        )
      }

      val schedules = root.objectList("schedules").mapNotNull { obj ->
        val medId = obj.longOrNull("medicationId") ?: return@mapNotNull null
        val hour = obj.intOrNull("hour")?.coerceIn(0, 23) ?: return@mapNotNull null
        val minute = obj.intOrNull("minute")?.coerceIn(0, 59) ?: return@mapNotNull null
        ScheduleEntity(
          id = obj.longOrNull("id") ?: 0L,
          medicationId = medId,
          hour = hour,
          minute = minute,
          daysOfWeekMask = obj.intOrNull("daysOfWeekMask") ?: 0b1111111,
          isEnabled = obj.boolOrNull("isEnabled") ?: true,
        )
      }

      val doseLogs = root.objectList("doseLogs").mapNotNull { obj ->
        val name = obj.stringOrNull("medicationName")?.trim().orEmpty()
        val takenAt = obj.longOrNull("takenAtMillis") ?: return@mapNotNull null
        if (name.isEmpty()) return@mapNotNull null
        DoseLogEntity(
          id = obj.longOrNull("id") ?: 0L,
          medicationId = obj.longOrNull("medicationId"),
          scheduleId = obj.longOrNull("scheduleId"),
          medicationName = name,
          dosage = obj.stringOrNull("dosage").orEmpty(),
          status = parseEnum(obj.stringOrNull("status"), DoseStatus.TAKEN),
          logSource = parseEnum(obj.stringOrNull("logSource"), DoseSource.MANUAL_ADHOC),
          scheduledDateKey = obj.stringOrNull("scheduledDateKey"),
          scheduledTimeMillis = obj.longOrNull("scheduledTimeMillis"),
          takenAtMillis = takenAt,
          notes = obj.stringOrNull("notes").orEmpty(),
          injectionSite = obj.stringOrNull("injectionSite")?.takeIf { it.isNotBlank() },
        )
      }

      val prnReminders = root.objectList("prnReminders").mapNotNull { obj ->
        val medId = obj.longOrNull("medicationId") ?: return@mapNotNull null
        val triggerAt = obj.longOrNull("triggerAtMillis") ?: return@mapNotNull null
        PrnReminderRecord(
          medicationId = medId,
          medicationName = obj.stringOrNull("medicationName").orEmpty(),
          dosage = obj.stringOrNull("dosage").orEmpty(),
          triggerAtMillis = triggerAt,
          createdAtMillis = obj.longOrNull("createdAtMillis") ?: exportedAtMillis,
        )
      }

      MedNoticeBackupPayload(
        format = format,
        schemaVersion = schemaVersion,
        appVersionName = appVersionName,
        exportedAtMillis = exportedAtMillis,
        medications = medications,
        schedules = schedules,
        doseLogs = doseLogs,
        prnReminders = prnReminders,
        preferences = preferences,
      )
    }
  }

  private fun indent(sb: StringBuilder, depth: Int): StringBuilder {
    repeat(depth * 2) { sb.append(' ') }
    return sb
  }

  private fun appendKeyValue(
    sb: StringBuilder,
    depth: Int,
    key: String,
    value: Any?,
    trailingComma: Boolean,
  ) {
    indent(sb, depth)
    sb.append('"').append(escapeJsonString(key)).append("\": ")
    when (value) {
      null -> sb.append("null")
      is String -> sb.append('"').append(escapeJsonString(value)).append('"')
      is Boolean -> sb.append(if (value) "true" else "false")
      is Number -> sb.append(value.toString())
      else -> sb.append('"').append(escapeJsonString(value.toString())).append('"')
    }
    if (trailingComma) sb.append(',')
    sb.append('\n')
  }

  internal fun escapeJsonString(value: String): String {
    val sb = StringBuilder(value.length + 8)
    for (ch in value) {
      when (ch) {
        '"' -> sb.append("\\\"")
        '\\' -> sb.append("\\\\")
        '\b' -> sb.append("\\b")
        '\u000C' -> sb.append("\\f")
        '\n' -> sb.append("\\n")
        '\r' -> sb.append("\\r")
        '\t' -> sb.append("\\t")
        else -> {
          if (ch.code < 0x20) {
            sb.append(String.format(Locale.US, "\\u%04x", ch.code))
          } else {
            sb.append(ch)
          }
        }
      }
    }
    return sb.toString()
  }

  private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
    if (raw.isNullOrBlank()) return fallback
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
  }

  private fun Map<String, Any?>.stringOrNull(key: String): String? = this[key] as? String

  private fun Map<String, Any?>.longOrNull(key: String): Long? = (this[key] as? Number)?.toLong()

  private fun Map<String, Any?>.intOrNull(key: String): Int? = (this[key] as? Number)?.toInt()

  private fun Map<String, Any?>.boolOrNull(key: String): Boolean? = this[key] as? Boolean

  @Suppress("UNCHECKED_CAST")
  private fun Map<String, Any?>.objectOrNull(key: String): Map<String, Any?>? =
    this[key] as? Map<String, Any?>

  @Suppress("UNCHECKED_CAST")
  private fun Map<String, Any?>.objectList(key: String): List<Map<String, Any?>> {
    val list = this[key] as? List<*> ?: return emptyList()
    return list.mapNotNull { it as? Map<String, Any?> }
  }
}
