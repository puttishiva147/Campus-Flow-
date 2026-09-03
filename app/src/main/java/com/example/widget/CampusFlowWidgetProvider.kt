package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.work.*
import java.util.concurrent.TimeUnit

class CampusFlowWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_UPDATE_WIDGET = "com.example.ACTION_UPDATE_CAMPUSFLOW_WIDGET"
        const val ACTION_REFRESH_WIDGET = "com.example.ACTION_REFRESH_WIDGET"
        private const val WORK_TAG_PERIODIC = "campusflow_widget_periodic_work"
        private const val WORK_TAG_ONETIME = "campusflow_widget_onetime_work"

        /**
         * Trigger an immediate background update of all CampusFlow home screen widgets.
         * Call this whenever local Room database records (timetable, attendance, exams) or user preferences change.
         */
        fun updateAllWidgets(context: Context) {
            try {
                val workRequest = OneTimeWorkRequestBuilder<CampusFlowWidgetUpdateWorker>()
                    .addTag(WORK_TAG_ONETIME)
                    .build()

                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    "campusflow_widget_immediate_update",
                    ExistingWorkPolicy.REPLACE,
                    workRequest
                )
            } catch (e: Exception) {
                Log.e("CampusFlowWidget", "Failed to enqueue immediate widget update", e)
            }
        }

        /**
         * Setup periodic background sync to keep countdowns and live class statuses updated.
         */
        fun schedulePeriodicUpdates(context: Context) {
            try {
                val periodicWorkRequest = PeriodicWorkRequestBuilder<CampusFlowWidgetUpdateWorker>(
                    15, TimeUnit.MINUTES
                ).setConstraints(
                    Constraints.Builder()
                        .setRequiresBatteryNotLow(false)
                        .build()
                ).addTag(WORK_TAG_PERIODIC)
                 .build()

                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    WORK_TAG_PERIODIC,
                    ExistingPeriodicWorkPolicy.KEEP,
                    periodicWorkRequest
                )
            } catch (e: Exception) {
                Log.e("CampusFlowWidget", "Failed to schedule periodic widget update worker", e)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        updateAllWidgets(context)
        schedulePeriodicUpdates(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAllWidgets(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        schedulePeriodicUpdates(context)
        updateAllWidgets(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        try {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_TAG_PERIODIC)
        } catch (e: Exception) {
            Log.e("CampusFlowWidget", "Error cancelling periodic widget work", e)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_WIDGET -> {
                Toast.makeText(context, "Updating CampusFlow Widget...", Toast.LENGTH_SHORT).show()
                updateAllWidgets(context)
            }
            ACTION_UPDATE_WIDGET,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                updateAllWidgets(context)
                schedulePeriodicUpdates(context)
            }
        }
    }
}
