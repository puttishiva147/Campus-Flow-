package com.example.receiver

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.work.*
import com.example.data.Assignment
import com.example.data.CampusFlowRepository
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Android WorkManager CoroutineWorker that checks upcoming assignment deadlines,
 * synchronizes them with the user's active courses/timetable, and triggers rich
 * local notifications for impending submission deadlines.
 */
class AssignmentDeadlineReminderWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        Log.d(TAG, "Executing WorkManager assignment deadline sync and notification check...")
        return try {
            val repository = CampusFlowRepository(appContext)
            val timetable = repository.dao.getTimetableList()
            val attendance = repository.dao.getAttendanceList()
            val exams = repository.dao.getExamsList()
            val assignments = repository.dao.getAssignmentsList()
            val academicTasks = repository.dao.getAllAcademicTasks()

            // 1. Sync & schedule exact system alarms via ReminderScheduler
            ReminderScheduler.scheduleAllReminders(
                context = appContext,
                timetable = timetable,
                exams = exams,
                assignments = assignments
            )

            // 2. Identify the user's active enrolled courses/subjects
            val activeCourses = (timetable.map { it.subject } + attendance.map { it.subject })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { it.lowercase(Locale.ROOT) }
                .toSet()

            Log.d(TAG, "Identified ${activeCourses.size} active user courses: $activeCourses")

            // 3. Filter pending assignments
            val pendingAssignments = assignments.filter { !it.isCompleted }
            checkAndNotifyUpcomingAssignments(pendingAssignments, activeCourses)

            // 4. Also check pending detected academic tasks
            val pendingTasks = academicTasks.filter { it.status.equals("Pending", ignoreCase = true) }
            checkAndNotifyAcademicTasks(pendingTasks, activeCourses)

            Log.d(TAG, "Assignment deadline check successfully completed.")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error checking assignment deadlines in WorkManager", e)
            Result.retry()
        }
    }

    /**
     * Inspects assignments, correlates them with enrolled courses, and sends local notifications
     * when due dates are approaching (e.g. today, tomorrow, or in a few hours).
     */
    private fun checkAndNotifyUpcomingAssignments(
        assignments: List<Assignment>,
        activeCourses: Set<String>
    ) {
        val prefs = appContext.getSharedPreferences(PREFS_ASSIGNMENT_NOTIFICATIONS, Context.MODE_PRIVATE)
        val now = Calendar.getInstance()
        val nowMillis = now.timeInMillis

        val sdfDateOnly = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sdfDateTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        for (assignment in assignments) {
            // Determine if assignment belongs to user's courses
            val isEnrolledCourse = activeCourses.isEmpty() || activeCourses.any {
                it.equals(assignment.subject.trim(), ignoreCase = true) ||
                assignment.subject.lowercase(Locale.ROOT).contains(it) ||
                it.contains(assignment.subject.lowercase(Locale.ROOT))
            }

            val dueMillis = parseDueDateTime(assignment.dueDateString, sdfDateOnly, sdfDateTime) ?: continue
            val diffMillis = dueMillis - nowMillis
            val diffHours = TimeUnit.MILLISECONDS.toHours(diffMillis)
            val diffMinutes = TimeUnit.MILLISECONDS.toMinutes(diffMillis)

            // Only notify for upcoming deadlines (due in the next 48 hours and not expired past 2 hours)
            if (diffMillis in -TimeUnit.HOURS.toMillis(2)..TimeUnit.HOURS.toMillis(48)) {
                val notificationStage = when {
                    diffMinutes in 0..180 -> STAGE_FINAL_CALL // Due in next 3 hours
                    diffHours in 0..24 -> STAGE_DUE_TODAY     // Due today (<24 hours)
                    diffHours in 25..48 -> STAGE_DUE_TOMORROW // Due tomorrow (24-48 hours)
                    diffMinutes < 0 -> STAGE_OVERDUE_WARNING   // Just reached due time
                    else -> null
                } ?: continue

                val notificationKey = "notif_${assignment.id}_${notificationStage}_${assignment.dueDateString}"
                val alreadyNotified = prefs.getBoolean(notificationKey, false)

                if (!alreadyNotified) {
                    val title: String
                    val message: String

                    val courseTag = if (assignment.subject.isNotBlank()) "[${assignment.subject}] " else ""

                    when (notificationStage) {
                        STAGE_FINAL_CALL -> {
                            val timeRemainingText = if (diffMinutes <= 60) "${diffMinutes}m" else "${diffHours}h"
                            title = "⏳ Urgent Deadline: $courseTag${assignment.title}"
                            message = "Due in $timeRemainingText! Make sure to finalize and submit your work on time."
                        }
                        STAGE_DUE_TODAY -> {
                            title = "📅 Assignment Due Today: $courseTag${assignment.title}"
                            message = "\"${assignment.title}\" for ${assignment.subject} is due today! Priority: ${assignment.priority}."
                        }
                        STAGE_DUE_TOMORROW -> {
                            title = "📌 Assignment Due Tomorrow: $courseTag${assignment.title}"
                            message = "Reminder: \"${assignment.title}\" is due tomorrow for ${assignment.subject}."
                        }
                        STAGE_OVERDUE_WARNING -> {
                            title = "⚠️ Deadline Alert: $courseTag${assignment.title}"
                            message = "The due date for \"${assignment.title}\" has arrived. Submit your pending task."
                        }
                        else -> {
                            title = "Assignment Reminder: $courseTag${assignment.title}"
                            message = "\"${assignment.title}\" is due soon for ${assignment.subject}."
                        }
                    }

                    val notificationId = 500000 + (assignment.id % 100000)
                    Log.d(TAG, "Triggering assignment local notification for ID ${assignment.id}: $title")

                    ReminderNotificationService.showNotification(
                        context = appContext,
                        id = notificationId,
                        title = title,
                        message = message,
                        type = "assignment",
                        subject = assignment.subject,
                        reminderMode = assignment.reminderMode
                    )

                    // Mark as notified in SharedPreferences
                    prefs.edit().putBoolean(notificationKey, true).apply()
                }
            }
        }
    }

    /**
     * Checks auto-detected academic tasks and sends notifications.
     */
    private fun checkAndNotifyAcademicTasks(
        tasks: List<com.example.data.AcademicTask>,
        activeCourses: Set<String>
    ) {
        val prefs = appContext.getSharedPreferences(PREFS_ASSIGNMENT_NOTIFICATIONS, Context.MODE_PRIVATE)
        val now = Calendar.getInstance()
        val nowMillis = now.timeInMillis
        val sdfDateOnly = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sdfDateTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        for (task in tasks) {
            if (!task.reminderEnabled) continue

            val dateStr = if (task.dueTime.isNotBlank()) "${task.dueDate} ${task.dueTime}" else task.dueDate
            val dueMillis = parseDueDateTime(dateStr, sdfDateOnly, sdfDateTime) ?: continue
            val diffMillis = dueMillis - nowMillis
            val diffHours = TimeUnit.MILLISECONDS.toHours(diffMillis)

            if (diffMillis in 0..TimeUnit.HOURS.toMillis(48)) {
                val stage = if (diffHours <= 24) STAGE_DUE_TODAY else STAGE_DUE_TOMORROW
                val notifKey = "task_${task.id}_${stage}_${task.dueDate}"

                if (!prefs.getBoolean(notifKey, false)) {
                    val notifId = 700000 + (task.id.hashCode() and 0x7FFFF)
                    val title = if (stage == STAGE_DUE_TODAY) {
                        "📅 Task Due Today: [${task.subject}] ${task.task}"
                    } else {
                        "📌 Task Due Tomorrow: [${task.subject}] ${task.task}"
                    }
                    val message = "${task.type} for ${task.subject} is due by ${task.dueTime} on ${task.dueDate}."

                    ReminderNotificationService.showNotification(
                        context = appContext,
                        id = notifId,
                        title = title,
                        message = message,
                        type = "assignment",
                        subject = task.subject,
                        reminderMode = "Notification"
                    )

                    prefs.edit().putBoolean(notifKey, true).apply()
                }
            }
        }
    }

    private fun parseDueDateTime(
        dateStr: String,
        sdfDateOnly: SimpleDateFormat,
        sdfDateTime: SimpleDateFormat
    ): Long? {
        return try {
            if (dateStr.contains(":") || dateStr.contains(" ")) {
                sdfDateTime.parse(dateStr.trim())?.time
            } else {
                // Set default due time to end of day (23:59:00)
                val parsed = sdfDateOnly.parse(dateStr.trim()) ?: return null
                val cal = Calendar.getInstance().apply {
                    time = parsed
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                cal.timeInMillis
            }
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        private const val TAG = "AssignmentDeadlineWorker"
        private const val PREFS_ASSIGNMENT_NOTIFICATIONS = "campusflow_assignment_notifications"

        private const val STAGE_DUE_TOMORROW = "tomorrow"
        private const val STAGE_DUE_TODAY = "today"
        private const val STAGE_FINAL_CALL = "final_call"
        private const val STAGE_OVERDUE_WARNING = "overdue"

        const val WORK_NAME_PERIODIC = "campusflow_assignment_deadline_periodic"
        const val WORK_NAME_IMMEDIATE = "campusflow_assignment_deadline_immediate"

        /**
         * Enqueues periodic WorkManager task to check assignment deadlines every 15 minutes.
         */
        fun enqueuePeriodicCheck(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                .setRequiresBatteryNotLow(false)
                .build()

            val syncRequest = PeriodicWorkRequestBuilder<AssignmentDeadlineReminderWorker>(15, TimeUnit.MINUTES)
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
            Log.d(TAG, "Periodic assignment deadline WorkManager task enqueued (15 minute interval).")
        }

        /**
         * Triggers an immediate one-time WorkManager task to check deadlines synced with courses.
         */
        fun enqueueImmediateCheck(context: Context) {
            val oneTimeRequest = OneTimeWorkRequestBuilder<AssignmentDeadlineReminderWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                oneTimeRequest
            )
            Log.d(TAG, "Immediate assignment deadline WorkManager task enqueued.")
        }
    }
}
