package com.example.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.Assignment
import com.example.data.Exam
import com.example.data.TimetableEntry
import java.text.SimpleDateFormat
import java.util.*

object ReminderScheduler {

    private const val PREFS_NAME = "campusflow_reminders"
    private const val KEY_SCHEDULED = "scheduled_request_codes"

    fun scheduleAllReminders(
        context: Context,
        timetable: List<TimetableEntry>,
        exams: List<Exam>,
        assignments: List<Assignment>
    ) {
        Log.d("ReminderScheduler", "Scheduling all reminders. Timetable: ${timetable.size}, Exams: ${exams.size}, Assignments: ${assignments.size}")
        
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        
        // 1. Cancel all previous alarms first to avoid duplicates or orphaned alarms
        cancelAllPreviousAlarms(context)

        val newlyScheduledCodes = mutableSetOf<String>()

        val securePrefs = context.getSharedPreferences("campusflow_secure_prefs", Context.MODE_PRIVATE)
        val defaultLectureMode = securePrefs.getString("default_reminder_mode", "Notification") ?: "Notification"

        // 2. Schedule Lecture Reminders (15 mins before class and at class start)
        timetable.forEach { entry ->
            val dayOfWeek = entry.dayOfWeek
            val startTime = entry.startTime

            // 15 minutes before class
            val time15MinsBefore = getNextOccurrenceInMillis(dayOfWeek, startTime, 15)
            val code15Mins = 100000 + entry.id
            scheduleAlarm(
                context,
                alarmManager,
                time15MinsBefore,
                code15Mins,
                "Upcoming Class in 15m",
                "${entry.subject} in ${entry.classroom} with ${entry.teacher}",
                "lecture",
                entry.subject,
                defaultLectureMode
            )
            newlyScheduledCodes.add(code15Mins.toString())

            // Exactly at class start
            val timeAtStart = getNextOccurrenceInMillis(dayOfWeek, startTime, 0)
            val codeStart = 200000 + entry.id
            scheduleAlarm(
                context,
                alarmManager,
                timeAtStart,
                codeStart,
                "Class Starting Now",
                "${entry.subject} in ${entry.classroom} with ${entry.teacher}",
                "lecture",
                entry.subject,
                defaultLectureMode
            )
            newlyScheduledCodes.add(codeStart.toString())
        }

        // 3. Schedule Exam Reminders (1 day before at 18:00 and morning of exam at 07:00)
        val examSdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        exams.forEach { exam ->
            try {
                val examDate = examSdf.parse("${exam.dateString} ${exam.timeString}")
                if (examDate != null) {
                    // 1 day before at 6:00 PM
                    val calDayBefore = Calendar.getInstance().apply {
                        time = examDate
                        add(Calendar.DAY_OF_YEAR, -1)
                        set(Calendar.HOUR_OF_DAY, 18)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (calDayBefore.timeInMillis > System.currentTimeMillis()) {
                        val codeDayBefore = 300000 + exam.id
                        scheduleAlarm(
                            context,
                            alarmManager,
                            calDayBefore.timeInMillis,
                            codeDayBefore,
                            "Exam Tomorrow: ${exam.subject}",
                            "Prepare yourself! Exam is tomorrow at ${exam.timeString} in ${exam.venue}.",
                            "exam",
                            exam.subject,
                            exam.reminderMode
                        )
                        newlyScheduledCodes.add(codeDayBefore.toString())
                    }

                    // Morning of exam at 7:00 AM
                    val calMorningOf = Calendar.getInstance().apply {
                        time = examDate
                        set(Calendar.HOUR_OF_DAY, 7)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (calMorningOf.timeInMillis > System.currentTimeMillis()) {
                        val codeMorning = 400000 + exam.id
                        scheduleAlarm(
                            context,
                            alarmManager,
                            calMorningOf.timeInMillis,
                            codeMorning,
                            "Exam Today: ${exam.subject}",
                            "Good luck! Exam is today at ${exam.timeString} in ${exam.venue}.",
                            "exam",
                            exam.subject,
                            exam.reminderMode
                        )
                        newlyScheduledCodes.add(codeMorning.toString())
                    }
                }
            } catch (e: Exception) {
                Log.e("ReminderScheduler", "Error scheduling exam reminder", e)
            }
        }

        // 4. Schedule Assignment Reminders (1 day before due date at 17:00)
        val assignmentSdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        assignments.forEach { assignment ->
            if (!assignment.isCompleted) {
                try {
                    val dueDate = assignmentSdf.parse(assignment.dueDateString)
                    if (dueDate != null) {
                        val calDayBefore = Calendar.getInstance().apply {
                            time = dueDate
                            add(Calendar.DAY_OF_YEAR, -1)
                            set(Calendar.HOUR_OF_DAY, 17)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        if (calDayBefore.timeInMillis > System.currentTimeMillis()) {
                            val codeAssignment = 500000 + assignment.id
                            scheduleAlarm(
                                context,
                                alarmManager,
                                calDayBefore.timeInMillis,
                                codeAssignment,
                                "Assignment Due Tomorrow",
                                "\"${assignment.title}\" for ${assignment.subject} is due tomorrow!",
                                "assignment",
                                assignment.subject,
                                assignment.reminderMode
                            )
                            newlyScheduledCodes.add(codeAssignment.toString())
                        }

                        // 15 minutes before deadline (e.g. 23:44 on due date)
                        val cal15MinsBeforeDeadline = Calendar.getInstance().apply {
                            time = dueDate
                            set(Calendar.HOUR_OF_DAY, 23)
                            set(Calendar.MINUTE, 44) // 15 mins before 23:59
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        if (cal15MinsBeforeDeadline.timeInMillis > System.currentTimeMillis()) {
                            val code15MinsDeadline = 600000 + assignment.id
                            scheduleAlarm(
                                context,
                                alarmManager,
                                cal15MinsBeforeDeadline.timeInMillis,
                                code15MinsDeadline,
                                "Assignment Deadline Approaching (15m)",
                                "\"${assignment.title}\" for ${assignment.subject} is due in 15 minutes! Submit now.",
                                "assignment",
                                assignment.subject,
                                assignment.reminderMode
                            )
                            newlyScheduledCodes.add(code15MinsDeadline.toString())
                        }
                    }
                } catch (e: Exception) {
                    Log.e("ReminderScheduler", "Error scheduling assignment reminder", e)
                }
            }
        }

        // 5. Store all scheduled request codes in SharedPreferences for clean future cancellation
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_SCHEDULED, newlyScheduledCodes).apply()
    }

    private fun cancelAllPreviousAlarms(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val scheduledSet = prefs.getStringSet(KEY_SCHEDULED, emptySet()) ?: emptySet()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)

        scheduledSet.forEach { codeStr ->
            val code = codeStr.toIntOrNull() ?: return@forEach
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }
        prefs.edit().remove(KEY_SCHEDULED).apply()
    }

    private fun scheduleAlarm(
        context: Context,
        alarmManager: AlarmManager,
        timeMillis: Long,
        requestCode: Int,
        title: String,
        message: String,
        type: String,
        subject: String = "",
        reminderMode: String = "Notification"
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("title", title)
            putExtra("message", message)
            putExtra("type", type)
            putExtra("id", requestCode)
            putExtra("subject", subject)
            putExtra("reminderMode", reminderMode)
        }
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
                // Exact delivery where Android has granted the special alarm permission.
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // Reliable idle-compatible fallback; Android may defer this slightly.
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            Log.e("ReminderScheduler", "SecurityException scheduling exact/allowWhileIdle alarm, falling back to basic set", e)
            alarmManager.set(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent)
        }
    }

    private fun getNextOccurrenceInMillis(dayOfWeek: Int, timeStr: String, minutesBefore: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            val calendarDay = when (dayOfWeek) {
                1 -> Calendar.MONDAY
                2 -> Calendar.TUESDAY
                3 -> Calendar.WEDNESDAY
                4 -> Calendar.THURSDAY
                5 -> Calendar.FRIDAY
                6 -> Calendar.SATURDAY
                7 -> Calendar.SUNDAY
                else -> Calendar.MONDAY
            }
            set(Calendar.DAY_OF_WEEK, calendarDay)

            val parts = timeStr.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull() ?: 9
            val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0

            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)

            if (minutesBefore > 0) {
                add(Calendar.MINUTE, -minutesBefore)
            }
        }

        // If scheduled time is in the past, add 1 week
        if (target.before(now)) {
            target.add(Calendar.WEEK_OF_YEAR, 1)
        }
        return target.timeInMillis
    }

    /**
     * Schedule notification reminder for auto-detected academic task.
     */
    fun scheduleAcademicTaskReminder(
        context: Context,
        task: com.example.data.AcademicTask
    ) {
        if (!task.reminderEnabled || task.status.equals("Completed", ignoreCase = true)) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        try {
            val dueDate = sdf.parse(task.dueDate) ?: return
            val (dueHour, dueMinute) = try {
                val parts = task.dueTime.split(":")
                Pair(parts.getOrNull(0)?.toIntOrNull() ?: 23, parts.getOrNull(1)?.toIntOrNull() ?: 59)
            } catch (e: Exception) {
                Pair(23, 59)
            }

            // Calculate trigger time based on reminder timing
            val triggerCal = Calendar.getInstance().apply {
                time = dueDate
                when (task.reminderTiming) {
                    "3_days_before" -> {
                        add(Calendar.DAY_OF_YEAR, -3)
                        set(Calendar.HOUR_OF_DAY, 9)
                        set(Calendar.MINUTE, 0)
                    }
                    "1_day_before" -> {
                        add(Calendar.DAY_OF_YEAR, -1)
                        set(Calendar.HOUR_OF_DAY, 17)
                        set(Calendar.MINUTE, 0)
                    }
                    "on_due_date" -> {
                        set(Calendar.HOUR_OF_DAY, 9)
                        set(Calendar.MINUTE, 0)
                    }
                    else -> {
                        add(Calendar.DAY_OF_YEAR, -1)
                        set(Calendar.HOUR_OF_DAY, 17)
                        set(Calendar.MINUTE, 0)
                    }
                }
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (triggerCal.timeInMillis > System.currentTimeMillis()) {
                val requestCode = 700000 + (task.id.hashCode() and 0x7FFFF)
                scheduleAlarm(
                    context = context,
                    alarmManager = alarmManager,
                    timeMillis = triggerCal.timeInMillis,
                    requestCode = requestCode,
                    title = "Academic Deadline: ${task.subject}",
                    message = "${task.task} (${task.type}) is due on ${task.dueDate} by ${task.dueTime}!",
                    type = "academic_task",
                    subject = task.subject,
                    reminderMode = "Notification"
                )
                Log.d("ReminderScheduler", "Scheduled academic deadline notification for ${task.subject} - ${task.task}")
            }
        } catch (e: Exception) {
            Log.e("ReminderScheduler", "Error scheduling academic task reminder", e)
        }
    }
}
