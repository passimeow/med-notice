package com.mednotice.app.notifications

import android.content.Context
import com.mednotice.app.domain.PrnReminderRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class PrnReminderStore(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _reminders = MutableStateFlow(readFromPrefs())
  val reminders: StateFlow<Map<Long, PrnReminderRecord>> = _reminders.asStateFlow()

  fun get(medicationId: Long): PrnReminderRecord? = _reminders.value[medicationId]

  fun getAll(): List<PrnReminderRecord> = _reminders.value.values.toList()

  fun upsert(record: PrnReminderRecord) {
    _reminders.update { current ->
      val updated = LinkedHashMap(current)
      updated[record.medicationId] = record
      writeToPrefs(updated)
      updated
    }
  }

  fun remove(medicationId: Long) {
    _reminders.update { current ->
      if (!current.containsKey(medicationId)) return@update current
      val updated = LinkedHashMap(current)
      updated.remove(medicationId)
      writeToPrefs(updated)
      updated
    }
  }

  fun replaceAll(records: List<PrnReminderRecord>) {
    val updated = LinkedHashMap<Long, PrnReminderRecord>()
    records.forEach { updated[it.medicationId] = it }
    _reminders.value = updated
    writeToPrefs(updated)
  }

  fun mergeAll(records: List<PrnReminderRecord>) {
    if (records.isEmpty()) return
    _reminders.update { current ->
      val updated = LinkedHashMap(current)
      records.forEach { incoming ->
        val existing = updated[incoming.medicationId]
        if (existing == null || incoming.triggerAtMillis > existing.triggerAtMillis) {
          updated[incoming.medicationId] = incoming
        }
      }
      writeToPrefs(updated)
      updated
    }
  }

  private fun readFromPrefs(): Map<Long, PrnReminderRecord> {
    val raw = prefs.getString(KEY_RECORDS, "").orEmpty()
    return PrnReminderRecord.decodeAll(raw)
  }

  private fun writeToPrefs(map: Map<Long, PrnReminderRecord>) {
    prefs.edit().putString(KEY_RECORDS, PrnReminderRecord.encodeAll(map.values)).apply()
  }

  companion object {
    private const val PREFS_NAME = "med_notice_prn_reminders"
    private const val KEY_RECORDS = "active_records"
  }
}
