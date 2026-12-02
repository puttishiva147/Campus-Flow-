package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.CampusFlowDatabaseHelper

object ReminderNotificationService {

    private const val CHANNEL_ID_NOTIFICATION = "campusflow_task_notifications_v2"
    private const val CHANNEL_NAME_NOTIFICATION = "CampusFlow Task Notifications"

    private const val CHANNEL_ID_ALARM = "campusflow_alarm_reminders_v2"
    private const val CHANNEL_NAME_ALARM = "CampusFlow Loud Alarm Alerts"

    private const val GROUP_KEY_LECTURES = "com.example.receiver.LECTURES"
    private const val GROUP_KEY_EXAMS = "com.example.receiver.EXAMS"

    fun showNotification(
        context: Context,
        id: Int,
        title: String,
        message: String,
        type: String,
        subject: String = "",
        reminderMode: String = "Notification"
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val isAlarm = reminderMode.equals("Alarm", ignoreCase = true)

        // Read CommunicationStyle from prefs
        val prefs = context.getSharedPreferences("campusflow_secure_prefs", Context.MODE_PRIVATE)
        val isHero = prefs.getString("communication_style", "DEFAULT") == "HERO"

        val finalTitle = if (isHero) {
            when {
                type.contains("lecture", ignoreCase = true) -> "Class in 15m! Time to slide in 🏃💨"
                type.contains("assignment", ignoreCase = true) -> "Deadline Alert! Don't get cooked ⏳"
                type.contains("exam", ignoreCase = true) -> "Tomorrow's game day! Lock in 💪"
                else -> title
            }
        } else title

        val finalMessage = if (isHero) {
            when {
                type.contains("assignment", ignoreCase = true) -> "Submit it before time: $subject! ⚡"
                type.contains("lecture", ignoreCase = true) -> "$subject lecture starts soon. Let's cook! 🍳"
                else -> message
            }
        } else message

        val channelId = if (isAlarm) CHANNEL_ID_ALARM else CHANNEL_ID_NOTIFICATION
        val channelName = if (isAlarm) CHANNEL_NAME_ALARM else CHANNEL_NAME_NOTIFICATION

        // Create advanced Notification Channels for Android 8.0+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val soundUri = if (isAlarm) {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }

            val audioUsage = if (isAlarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(audioUsage)
                .build()

            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = if (isAlarm) "CampusFlow high-priority alarm reminders" else "CampusFlow lecture, assignment and exam reminders. Notifications remain visible when your phone is silent or vibrating."
                enableLights(true)
                enableVibration(true)
                vibrationPattern = if (isAlarm) longArrayOf(0, 800, 400, 800, 400, 800) else longArrayOf(0, 400, 200, 400)
                setSound(soundUri, audioAttributes)
                setShowBadge(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Action 1: Open the Application
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("navigation_target", "dashboard")
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            id * 10 + 1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 2: Snooze (fires broadcast to NotificationActionReceiver)
        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = "ACTION_SNOOZE"
            putExtra("id", id)
            putExtra("title", title)
            putExtra("message", message)
            putExtra("type", type)
            putExtra("subject", subject)
            putExtra("reminderMode", reminderMode)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            id * 10 + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 3: Mark as Attended (fires broadcast to NotificationActionReceiver)
        val attendIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = "ACTION_MARK_ATTENDED"
            putExtra("id", id)
            putExtra("subject", subject)
        }
        val attendPendingIntent = PendingIntent.getBroadcast(
            context,
            id * 10 + 3,
            attendIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = if (isAlarm) {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }

        // High-fidelity styling based on event type
        val colorAccent = when (type) {
            "lecture" -> 0xFFFF9500.toInt() // Warm Amber Gold Accent
            "exam" -> 0xFFFF3B30.toInt()    // Critical Alert Red
            "assignment" -> 0xFF34C759.toInt() // Success Green
            else -> 0xFFFFFFFF.toInt()      // Monochromatic Crisp White Accent
        }

        val groupKey = when (type) {
            "lecture" -> GROUP_KEY_LECTURES
            "exam" -> GROUP_KEY_EXAMS
            else -> null
        }

        val iconResId = context.resources.getIdentifier("ic_launcher_foreground", "drawable", context.packageName)
        val finalIconId = if (iconResId != 0) iconResId else android.R.drawable.ic_dialog_info

        val displayTitle = if (isAlarm) "[ALARM] $finalTitle" else finalTitle
        val category = if (isAlarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(finalIconId)
            .setContentTitle(displayTitle)
            .setContentText(finalMessage)
            .setAutoCancel(true)
            .setColor(colorAccent)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(category)
            .setContentIntent(openPendingIntent)
            .setVibrate(if (isAlarm) longArrayOf(0, 800, 400, 800, 400, 800) else longArrayOf(0, 400, 200, 400))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        // Add dynamic Interactive Actions
        builder.addAction(android.R.drawable.ic_lock_idle_alarm, "Snooze 5m", snoozePendingIntent)

        if (type == "lecture" && subject.isNotEmpty()) {
            builder.addAction(android.R.drawable.checkbox_on_background, "Mark Attended", attendPendingIntent)
        }

        if (groupKey != null) {
            builder.setGroup(groupKey)
        }

        notificationManager.notify(id, builder.build())

        // Trigger Instant Floating Pop-up Message Card overlay (Display Over Apps / On-Screen)
        try {
            com.example.service.FloatingOverlayService.triggerOverlay(
                context = context,
                title = title,
                message = message,
                category = when (type) {
                    "lecture" -> "TIMETABLE"
                    "exam" -> "EXAM"
                    else -> "REMINDER"
                },
                route = if (type == "lecture") "timetable" else if (type == "exam") "exams" else "dashboard"
            )
        } catch (e: Exception) {
            android.util.Log.e("ReminderNotificationService", "Failed to trigger instant floating message popup", e)
        }

        // Ensure we trigger a summary notification for the group on older devices
        if (groupKey != null) {
            val summaryNotification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(context.resources.getIdentifier("ic_launcher_foreground", "drawable", context.packageName))
                .setContentTitle(if (groupKey == GROUP_KEY_LECTURES) "Scheduled Lectures" else "Impending Exams")
                .setContentText("You have multiple class updates.")
                .setGroup(groupKey)
                .setGroupSummary(true)
                .setAutoCancel(true)
                .build()
            notificationManager.notify(groupKey.hashCode(), summaryNotification)
        }
    }
}
