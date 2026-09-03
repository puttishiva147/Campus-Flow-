package com.example.receiver

import android.content.Context
import android.util.Log
import androidx.work.*
import com.example.data.CampusFlowRepository
import com.example.data.TimetableEntry
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Android WorkManager CoroutineWorker that reads the user's saved timetable,
 * calculates upcoming classes, schedules exact alarms 15 minutes prior to class start,
 * and posts immediate local notifications if a class begins within 15 minutes.
 */
class TimetableReminderWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        Log.d(TAG, "WorkManager executing timetable check & reminder scheduling...")
        return try {
            val repository = CampusFlowRepository(appContext)
            val timetable = repository.dao.getTimetableList()
            val exams = repository.dao.getExamsList()
            val assignments = repository.dao.getAssignmentsList()

            // 1. Delegate full alarm scheduling (including 15 mins before class) to ReminderScheduler
            ReminderScheduler.scheduleAllReminders(
                context = appContext,
                timetable = timetable,
                exams = exams,
                assignments = assignments
            )

            // 2. Perform real-time window check for classes starting within the next 15 minutes
            checkAndNotifyUpcomingClasses(timetable)

            Log.d(TAG, "Timetable reminder worker successfully completed for ${timetable.size} classes.")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error executing TimetableReminderWorker", e)
            Result.retry()
        }
    }

    private fun checkAndNotifyUpcomingClasses(timetable: List<TimetableEntry>) {
        val now = Calendar.getInstance()
        val currentDay = when (now.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }

        val currentHour = now.get(Calendar.HOUR_OF_DAY)
        val currentMinute = now.get(Calendar.MINUTE)
        val currentTotalMinutes = currentHour * 60 + currentMinute

        timetable.filter { it.dayOfWeek == currentDay }.forEach { entry ->
            val parts = entry.startTime.split(":")
            val classHour = parts.getOrNull(0)?.toIntOrNull() ?: return@forEach
            val classMinute = parts.getOrNull(1)?.toIntOrNull() ?: return@forEach
            val classTotalMinutes = classHour * 60 + classMinute

            val minutesUntilClass = classTotalMinutes - currentTotalMinutes

            // If class starts within 15 minutes (between 0 and 15 minutes from now)
            if (minutesUntilClass in 0..15) {
                Log.d(TAG, "Class '${entry.subject}' begins in $minutesUntilClass mins. Triggering local notification.")
                val notificationId = 100000 + entry.id
                ReminderNotificationService.showNotification(
                    context = appContext,
                    id = notificationId,
                    title = "Upcoming Class in ${minutesUntilClass}m",
                    message = "${entry.subject} in ${entry.classroom} with ${entry.teacher}",
                    type = "lecture",
                    subject = entry.subject,
                    reminderMode = "Notification"
                )
            }
        }
    }

    companion object {
        private const val TAG = "TimetableReminderWorker"
        const val WORK_NAME_PERIODIC = "campusflow_timetable_reminder_periodic"
        const val WORK_NAME_IMMEDIATE = "campusflow_timetable_reminder_immediate"

        /**
         * Enqueues periodic WorkManager task to check timetable and keep reminders updated.
         */
        fun enqueuePeriodicCheck(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                .setRequiresBatteryNotLow(false)
                .build()

            val syncRequest = PeriodicWorkRequestBuilder<TimetableReminderWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                syncRequest
            )
            Log.d(TAG, "Periodic WorkManager task enqueued (15 minute interval).")
        }

        /**
         * Triggers an immediate WorkManager task to process timetable and schedule reminders.
         */
        fun enqueueImmediateCheck(context: Context) {
            val oneTimeRequest = OneTimeWorkRequestBuilder<TimetableReminderWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                oneTimeRequest
            )
            Log.d(TAG, "Immediate WorkManager task enqueued.")
        }
    }
}
