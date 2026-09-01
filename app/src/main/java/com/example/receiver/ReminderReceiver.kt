package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "CampusFlow Reminder"
        val message = intent.getStringExtra("message") ?: "You have an upcoming event."
        val type = intent.getStringExtra("type") ?: "general"
        val id = intent.getIntExtra("id", 0)
        val subject = intent.getStringExtra("subject") ?: ""
        val reminderMode = intent.getStringExtra("reminderMode") ?: "Notification"

        Log.d("ReminderReceiver", "Received alarm! Title: $title, Msg: $message, Type: $type, Mode: $reminderMode, Subject: $subject")

        try {
            ReminderNotificationService.showNotification(
                context = context,
                id = id,
                title = title,
                message = message,
                type = type,
                subject = subject,
                reminderMode = reminderMode
            )
        } catch (e: Exception) {
            Log.e("ReminderReceiver", "Failed to trigger notification service", e)
        }
    }
}
