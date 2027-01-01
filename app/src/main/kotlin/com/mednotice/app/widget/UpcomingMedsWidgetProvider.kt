package com.mednotice.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.mednotice.app.MainActivity
import com.mednotice.app.MedNoticeApplication
import com.mednotice.app.R
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.notifications.ReminderReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UpcomingMedsWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    refreshWidgetsAsync(context, appWidgetManager, appWidgetIds)
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    refreshWidgetsAsync(context, appWidgetManager, intArrayOf(appWidgetId))
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    val action = intent.action ?: return
    when (action) {
      ACTION_WIDGET_REFRESH -> {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, UpcomingMedsWidgetProvider::class.java))
        if (ids.isNotEmpty()) {
          refreshWidgetsAsync(context, manager, ids)
        }
      }

      ACTION_WIDGET_TAKE_DOSE -> {
        val app = context.applicationContext as? MedNoticeApplication ?: return
        val container = app.container
        val medicationId = intent.getLongExtra(ReminderReceiver.EXTRA_MEDICATION_ID, -1L)
        val scheduleId = intent.getLongExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, 0L)
        val medicationName = intent.getStringExtra(ReminderReceiver.EXTRA_MEDICATION_NAME).orEmpty()
        val dosage = intent.getStringExtra(ReminderReceiver.EXTRA_DOSAGE).orEmpty()
        val isPrnReminder = intent.getBooleanExtra(ReminderReceiver.EXTRA_IS_PRN_REMINDER, false)
        val dateKey = intent.getStringExtra(EXTRA_DATE_KEY).orEmpty()

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
          try {
            if (isPrnReminder && medicationId > 0L) {
              container.notificationHelper.cancelAllNotificationsForPrn(medicationId)
              container.repository.cancelPrnReminder(medicationId)
              val med = container.repository.getMedicationById(medicationId)
              if (med != null) {
                container.repository.logAsNeededDose(
                  medication = med,
                  dosageOverride = dosage.takeIf { it.isNotBlank() },
                )
              }
            } else if (scheduleId > 0L && medicationId > 0L) {
              container.reminderScheduler.cancelAllFollowUps(scheduleId)
              container.notificationHelper.cancelAllNotificationsForSchedule(scheduleId)
              if (dateKey.isNotBlank()) {
                container.repository.markScheduledDose(
                  medicationId = medicationId,
                  scheduleId = scheduleId,
                  medicationName = medicationName,
                  dosage = dosage,
                  status = DoseStatus.TAKEN,
                  dateKey = dateKey,
                )
              } else {
                container.repository.markScheduledDose(
                  medicationId = medicationId,
                  scheduleId = scheduleId,
                  medicationName = medicationName,
                  dosage = dosage,
                  status = DoseStatus.TAKEN,
                )
              }
            }
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, UpcomingMedsWidgetProvider::class.java))
            updateWidgetInstances(context, container, manager, ids)
          } finally {
            pendingResult.finish()
          }
        }
      }
    }
  }

  private fun refreshWidgetsAsync(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    if (appWidgetIds.isEmpty()) return
    val app = context.applicationContext as? MedNoticeApplication ?: return
    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        updateWidgetInstances(context, app.container, appWidgetManager, appWidgetIds)
      } finally {
        pendingResult.finish()
      }
    }
  }

  private suspend fun updateWidgetInstances(
    context: Context,
    container: com.mednotice.app.di.AppContainer,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    if (appWidgetIds.isEmpty()) return
    val medsWithSchedules = container.repository.getAllActiveMedicationsWithSchedules()
    val allLogs = container.repository.getAllDoseLogs()
    val prnReminders = container.prnReminderStore.reminders.value

    for (widgetId in appWidgetIds) {
      val options = appWidgetManager.getAppWidgetOptions(widgetId)
      val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
      val maxRows = UpcomingWidgetStateBuilder.maxRowsForWidgetHeightDp(minHeightDp)
      val state = UpcomingWidgetStateBuilder.build(
        medicationsWithSchedules = medsWithSchedules,
        allLogs = allLogs,
        prnReminders = prnReminders,
        maxRows = maxRows,
      )
      val views = buildRemoteViews(context, state, widgetId)
      appWidgetManager.updateAppWidget(widgetId, views)
    }
  }

  private fun buildRemoteViews(
    context: Context,
    state: UpcomingWidgetState,
    widgetId: Int,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_upcoming_meds)

    views.setTextViewText(R.id.widget_subtitle, state.dateSubtitle)
    views.setTextViewText(R.id.widget_progress_pill, state.progressPillText)

    val openAppIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openAppPending = PendingIntent.getActivity(
      context,
      REQUEST_CODE_OPEN_APP + widgetId,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    views.setOnClickPendingIntent(R.id.widget_header, openAppPending)
    views.setOnClickPendingIntent(R.id.widget_empty_container, openAppPending)
    views.setOnClickPendingIntent(R.id.widget_overflow_text, openAppPending)

    val openManualLogIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(MainActivity.EXTRA_OPEN_MANUAL_LOG, true)
    }
    val openManualLogPending = PendingIntent.getActivity(
      context,
      REQUEST_CODE_MANUAL_LOG + widgetId,
      openManualLogIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    views.setOnClickPendingIntent(R.id.widget_log_button, openManualLogPending)

    if (state.visibleItems.isEmpty()) {
      views.setViewVisibility(R.id.widget_empty_container, View.VISIBLE)
      views.setTextViewText(R.id.widget_empty_title, state.emptyTitle)
      views.setTextViewText(R.id.widget_empty_subtitle, state.emptySubtitle)
    } else {
      views.setViewVisibility(R.id.widget_empty_container, View.GONE)
    }

    ROW_SLOTS.forEachIndexed { index, slot ->
      val item = state.visibleItems.getOrNull(index)
      if (item == null) {
        views.setViewVisibility(slot.containerId, View.GONE)
      } else {
        views.setViewVisibility(slot.containerId, View.VISIBLE)
        views.setInt(
          slot.containerId,
          "setBackgroundResource",
          if (item.isDue) R.drawable.widget_row_due_bg else R.drawable.widget_row_bg,
        )
        views.setTextViewText(slot.nameId, item.medicationName)
        views.setTextViewText(slot.metaId, item.metaLine)
        views.setTextViewText(
          slot.actionId,
          if (item.isInjectable) "Site →" else "✓ Take",
        )
        views.setInt(
          slot.actionId,
          "setBackgroundResource",
          if (item.isDue || !item.isInjectable) R.drawable.widget_pill_primary else R.drawable.widget_pill_tonal,
        )
        views.setTextColor(
          slot.actionId,
          context.getColor(
            if (item.isDue || !item.isInjectable) R.color.widget_on_primary else R.color.widget_on_primary_container,
          ),
        )

        views.setOnClickPendingIntent(slot.containerId, openAppPending)
        val actionPendingIntent = if (item.isInjectable) {
          buildOpenReminderSheetPendingIntent(context, item, widgetId * 10 + index)
        } else {
          buildTakeBroadcastPendingIntent(context, item, widgetId * 10 + index)
        }
        views.setOnClickPendingIntent(slot.actionId, actionPendingIntent)
      }
    }

    if (state.overflowCount > 0) {
      views.setViewVisibility(R.id.widget_overflow_text, View.VISIBLE)
      views.setTextViewText(
        R.id.widget_overflow_text,
        "+ ${state.overflowCount} more upcoming today · tap to view",
      )
    } else {
      views.setViewVisibility(R.id.widget_overflow_text, View.GONE)
    }

    return views
  }

  private fun buildTakeBroadcastPendingIntent(
    context: Context,
    item: UpcomingWidgetDoseItem,
    slotSeed: Int,
  ): PendingIntent {
    val intent = Intent(context, UpcomingMedsWidgetProvider::class.java).apply {
      action = ACTION_WIDGET_TAKE_DOSE
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, item.medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, item.scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, item.medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, item.dosage)
      putExtra(ReminderReceiver.EXTRA_IS_PRN_REMINDER, item.isPrnReminder)
      putExtra(EXTRA_DATE_KEY, item.dateKey)
    }
    return PendingIntent.getBroadcast(
      context,
      REQUEST_CODE_TAKE_BASE + slotSeed,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun buildOpenReminderSheetPendingIntent(
    context: Context,
    item: UpcomingWidgetDoseItem,
    slotSeed: Int,
  ): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(ReminderReceiver.EXTRA_OPEN_REMINDER_SHEET, true)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, item.medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, item.scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, item.medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, item.dosage)
      putExtra(ReminderReceiver.EXTRA_SCHEDULED_TIME_TEXT, item.scheduledTimeText)
      putExtra(ReminderReceiver.EXTRA_IS_PRN_REMINDER, item.isPrnReminder)
      if (!item.injectionGuidance.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_GUIDANCE, item.injectionGuidance)
      }
      if (!item.suggestedInjectionSite.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_SITE, item.suggestedInjectionSite)
      }
    }
    return PendingIntent.getActivity(
      context,
      REQUEST_CODE_SITE_BASE + slotSeed,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private data class WidgetRowSlot(
    val containerId: Int,
    val nameId: Int,
    val metaId: Int,
    val actionId: Int,
  )

  companion object {
    const val ACTION_WIDGET_TAKE_DOSE = "com.mednotice.app.widget.ACTION_TAKE_DOSE"
    const val ACTION_WIDGET_REFRESH = "com.mednotice.app.widget.ACTION_REFRESH"
    private const val EXTRA_DATE_KEY = "extra_widget_date_key"

    private const val REQUEST_CODE_OPEN_APP = 800_000
    private const val REQUEST_CODE_MANUAL_LOG = 810_000
    private const val REQUEST_CODE_TAKE_BASE = 820_000
    private const val REQUEST_CODE_SITE_BASE = 830_000

    private val ROW_SLOTS = listOf(
      WidgetRowSlot(R.id.widget_row_0, R.id.widget_row_0_name, R.id.widget_row_0_meta, R.id.widget_row_0_action),
      WidgetRowSlot(R.id.widget_row_1, R.id.widget_row_1_name, R.id.widget_row_1_meta, R.id.widget_row_1_action),
      WidgetRowSlot(R.id.widget_row_2, R.id.widget_row_2_name, R.id.widget_row_2_meta, R.id.widget_row_2_action),
      WidgetRowSlot(R.id.widget_row_3, R.id.widget_row_3_name, R.id.widget_row_3_meta, R.id.widget_row_3_action),
    )

    fun requestRefresh(context: Context) {
      val appContext = context.applicationContext
      val manager = AppWidgetManager.getInstance(appContext)
      val component = ComponentName(appContext, UpcomingMedsWidgetProvider::class.java)
      val ids = manager.getAppWidgetIds(component)
      if (ids.isEmpty()) return
      val refreshIntent = Intent(appContext, UpcomingMedsWidgetProvider::class.java).apply {
        action = ACTION_WIDGET_REFRESH
      }
      appContext.sendBroadcast(refreshIntent)
    }

    fun requestPinWidget(context: Context): Boolean {
      val manager = AppWidgetManager.getInstance(context)
      if (!manager.isRequestPinAppWidgetSupported) return false
      val provider = ComponentName(context, UpcomingMedsWidgetProvider::class.java)
      return manager.requestPinAppWidget(provider, null, null)
    }
  }
}
