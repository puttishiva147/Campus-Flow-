package com.example.receiver

import android.content.Context
import android.util.Log
import androidx.work.*
import com.example.data.CampusFlowRepository
import java.util.concurrent.TimeUnit

class ReminderSyncWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        Log.d("ReminderSyncWorker", "WorkManager executing periodic timetable & assignment reminder sync...")
        return try {
            val repository = CampusFlowRepository(appContext)
            val timetable = repository.dao.getTimetableList()
            val exams = repository.dao.getExamsList()
            val assignments = repository.dao.getAssignmentsList()

            ReminderScheduler.scheduleAllReminders(
                context = appContext,
                timetable = timetable,
                exams = exams,
                assignments = assignments
            )
            Log.d("ReminderSyncWorker", "Periodic reminder sync completed. Classes: ${timetable.size}, Assignments: ${assignments.size}")
            Result.success()
        } catch (e: Exception) {
            Log.e("ReminderSyncWorker", "Error in periodic reminder sync", e)
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "campusflow_periodic_reminder_sync"

        fun enqueuePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                .build()

            val syncRequest = PeriodicWorkRequestBuilder<ReminderSyncWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                syncRequest
            )
            Log.d("ReminderSyncWorker", "WorkManager periodic sync enqueued (runs every 12 hours).")
        }

        fun triggerImmediateSync(context: Context) {
            val oneTimeRequest = OneTimeWorkRequestBuilder<ReminderSyncWorker>().build()
            WorkManager.getInstance(context).enqueue(oneTimeRequest)
            Log.d("ReminderSyncWorker", "WorkManager immediate reminder sync enqueued.")
        }
    }
}
